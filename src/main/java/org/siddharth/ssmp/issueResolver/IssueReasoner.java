package org.siddharth.ssmp.issueResolver;

import java.io.*;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.InvocationTargetException;
import java.net.*;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.FileLockInterruptionException;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.UnsupportedCharsetException;
import java.nio.file.*;
import java.sql.*;
import java.time.DateTimeException;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.PatternSyntaxException;
import javax.net.ssl.SSLException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;

public final class IssueReasoner {

    private static final List<Rule> RULES = List.of(
            // thx a lot claude :D
            rule(Throwable.class, "I think we've run out of threads or memory here.", "I'd check thread counts, memory usage and how executors get created. Please don't auto-retry this one.", 92, "unable to create new native thread", "outofmemoryerror"),
            rule(OutOfMemoryError.class, "We've run out of Java heap.", "I'd grab a heap dump and look for collections or caches that keep growing before you just raise -Xmx.", 95, "heap space", "gc overhead"),
            rule(OutOfMemoryError.class, "Metaspace is full. I usually see this with class loader leaks or too many plugin reloads.", "I'd do a full restart instead of a reload, then hunt for class loader leaks.", 95, "metaspace"),
            rule(OutOfMemoryError.class, "The JVM couldn't get the memory it asked for.", "I'd look at memory usage and whatever was being allocated. Don't auto-retry it.", 92),
            rule(StackOverflowError.class, "We blew the call stack, and my bet is recursion that never stops.", "Look for the repeating frames in the stack trace and fix the exit condition there.", 95),

            rule(UnsupportedClassVersionError.class, "This class was built for a newer Java than the one you're running.", "Either run a newer Java, or compile with a lower --release target.", 95),
            rule(NoSuchMethodError.class, "We're calling a method that was there at compile time but isn't now.", "I'd line up your server API and library versions, then rebuild.", 92),
            rule(NoSuchFieldError.class, "We're using a field that was there at compile time but isn't now.", "I'd line up the library versions and rebuild.", 92),
            rule(AbstractMethodError.class, "Something is missing a method that the runtime interface expects.", "I'd rebuild against the same API version your server runs.", 90),
            rule(IllegalAccessError.class, "Some code is poking at a class or member it isn't allowed to touch.", "I'd check for mismatched library versions or a visibility change.", 85),
            rule(IncompatibleClassChangeError.class, "These compiled classes don't agree with each other anymore.", "I'd do a clean rebuild against the libraries you actually run with.", 88),
            rule(NoClassDefFoundError.class, "This class already failed its static setup earlier, so Java won't touch it again.", "Scroll up to the first ExceptionInInitializerError. That's the one I'd fix.", 92, "could not initialize class"),
            rule(NoClassDefFoundError.class, "A class we had at compile time is missing at runtime.", "I'd shade it into your jar or declare it as a plugin dependency.", 92),
            rule(ClassNotFoundException.class, "I tried loading a class by name and couldn't find it.", "Double-check the class name, packaging, relocation and class loader for me.", 90),
            rule(UnsatisfiedLinkError.class, "A native library or method wouldn't link.", "Make sure the library is there and matches your OS and CPU.", 90),
            rule(VerifyError.class, "The JVM rejected this bytecode.", "I'd look at bytecode tools, obfuscation and library versions, then clean rebuild.", 85),
            rule(ClassFormatError.class, "This class file looks broken to me.", "I'd rebuild or swap out that jar.", 85),
            rule(ExceptionInInitializerError.class, "Something blew up inside a static initializer.", "Check the nested cause, then the static fields and blocks in that class.", 85),
            rule(LinkageError.class, "These classes won't link. You might have clashing copies of a library.", "I'd check whether two class loaders are loading it, and relocate shaded packages.", 82),

            rule(NullPointerException.class, "We touched something that was null.", "Go to the reported line and make sure that value is set or checked first.", 75),
            rule(ClassCastException.class, "We tried casting an object to a type it isn't.", "I'd add an instanceof check and look for raw generics or duplicate classes.", 85),
            rule(ArrayIndexOutOfBoundsException.class, "We went outside the bounds of an array.", "Check that index against the array length, and don't forget empty arrays.", 90),
            rule(StringIndexOutOfBoundsException.class, "We sliced or read past the end of a string.", "I'd check the length, and whether indexOf returned -1, before slicing.", 90),
            rule(IndexOutOfBoundsException.class, "We asked a list or buffer for an index it doesn't have.", "Check the index against the current size, especially when it's empty.", 88),
            rule(NegativeArraySizeException.class, "We tried making an array with a negative size.", "Check the size math. I'd watch for integer overflow too.", 92),
            rule(ArrayStoreException.class, "We put the wrong kind of object into an array.", "Check what type that array really holds at runtime.", 88),
            rule(ArithmeticException.class, "Looks like we divided by zero.", "Just check the divisor before doing the math.", 95, "by zero"),
            rule(ArithmeticException.class, "Some math went wrong here.", "I'd check overflow, rounding mode and BigDecimal precision.", 80),
            rule(ConcurrentModificationException.class, "We changed a collection while looping over it.", "Try removeIf, Iterator.remove, a copy or a concurrent collection. Check other threads too.", 90),

            rule(NumberFormatException.class, "I couldn't turn that text into a number.", "Trim and validate the input, and handle the bad values.", 92),
            rule(PatternSyntaxException.class, "That regex isn't valid.", "Fix the pattern, or use Pattern.quote if you meant plain text.", 95),
            rule(IllegalThreadStateException.class, "We did something with a thread that its state doesn't allow.", "Make sure you aren't starting the same Thread twice.", 88),
            rule(InvalidPathException.class, "That file path has something invalid in it.", "I'd clean up the input and build the path with Path.resolve.", 92),
            rule(UnsupportedCharsetException.class, "Java doesn't support the charset we asked for.", "I'd just use one from StandardCharsets.", 92),
            rule(IllegalFormatException.class, "The format string and its arguments don't match.", "Check the specifiers, argument types and how many you passed.", 92),
            rule(IllegalArgumentException.class, "A method got a value it won't accept.", "Check what you passed in, its range and what the method expects.", 70),

            rule(CancellationException.class, "This async task got cancelled before we read its result.", "Find out who cancels the future and handle that case on purpose.", 85),
            rule(IllegalStateException.class, "I think we called the server from the wrong thread.", "Hop back to the main or owning thread with the scheduler.", 90, "asynchronous", "async"),
            rule(IllegalStateException.class, "We reused a stream that was already used up.", "Make a fresh stream for each terminal operation.", 95, "stream has already been"),
            rule(IllegalStateException.class, "We used something after it was closed.", "Check how long it lives, especially around async tasks and plugin disable.", 85, "closed"),
            rule(IllegalStateException.class, "We called this while the object wasn't ready for it.", "I'd check your startup order and lifecycle.", 70),
            rule(InputMismatchException.class, "Scanner got input of a type we didn't expect.", "Use the hasNext methods before reading.", 90),
            rule(NoSuchElementException.class, "We asked for an item, but there was nothing left.", "Check isPresent, hasNext or isEmpty first.", 85),
            rule(UnsupportedOperationException.class, "This object won't do that. You're often looking at an immutable collection here.", "Copy it into a mutable one, or pick a type that supports it.", 82),

            rule(DateTimeParseException.class, "I couldn't parse that date or time.", "Make your DateTimeFormatter pattern match the input, and check the locale.", 92),
            rule(DateTimeException.class, "That date or time value doesn't work.", "Check the field ranges, time zone and temporal type.", 82),

            rule(InaccessibleObjectException.class, "Java's module rules blocked our reflection.", "Use a public API if you can, or add the right --add-opens flag.", 92),
            rule(NoSuchMethodException.class, "I couldn't find that method or constructor through reflection.", "Check the name, parameter types and runtime version.", 88),
            rule(NoSuchFieldException.class, "I couldn't find that field through reflection.", "Check the field name and runtime version.", 88),
            rule(IllegalAccessException.class, "Reflection wasn't allowed to access that member.", "Check its visibility and module access.", 85),
            rule(InstantiationException.class, "Reflection couldn't create the object.", "Make sure the class is concrete and has a fitting constructor.", 85),
            rule(InvocationTargetException.class, "The method we called through reflection threw an error.", "The target exception is the one I'd read.", 60),

            rule(RejectedExecutionException.class, "An executor turned our task down. It's probably shut down or full.", "Check its lifecycle, queue size and anything submitting during plugin disable.", 90),
            rule(InterruptedException.class, "A thread got interrupted while it was waiting.", "Restore the interrupt flag and let the task stop cleanly.", 85),
            rule(TimeoutException.class, "Something timed out on us.", "Find what was blocking it. Only retry if it's safe, and cap the retries.", 80),
            rule(BrokenBarrierException.class, "A thread barrier broke.", "See if one of the threads got interrupted or timed out.", 82),
            rule(IllegalMonitorStateException.class, "We called wait, notify or unlock without holding the lock.", "Do it inside the matching synchronized block, or grab the lock first.", 92),
            rule(ExecutionException.class, "An async task failed on us.", "The nested cause will tell you more, so start there.", 60),
            rule(CompletionException.class, "A CompletableFuture stage failed.", "Check the nested cause and handle it with exceptionally or handle.", 60),

            rule(NoSuchFileException.class, "I can't find that file or directory.", "Check the path, then create the parent folders or restore the file.", 92),
            rule(FileAlreadyExistsException.class, "That file or directory is already there.", "Pick another name, or decide on purpose that overwriting is safe.", 92),
            rule(java.nio.file.AccessDeniedException.class, "We were denied access to the filesystem.", "Check permissions, ownership and whether another process has the file.", 92),
            rule(DirectoryNotEmptyException.class, "That folder isn't empty, so it wouldn't delete.", "Have a look inside before you delete anything.", 92),
            rule(FileSystemException.class, "A filesystem operation failed on us.", "Check the path, permissions, disk space and file locks.", 80),
            rule(FileNotFoundException.class, "Permissions stopped us from opening this.", "Check that the server process can access that file or folder.", 92, "permission denied", "access is denied"),
            rule(FileNotFoundException.class, "I couldn't find or open that file.", "Check the path, and make sure it isn't a directory.", 88),
            rule(IOException.class, "You're out of disk space or over quota.", "Free some space, then check any files we wrote recently.", 95, "no space left", "not enough space", "quota exceeded"),
            rule(IOException.class, "We hit the open file limit.", "Close streams with try-with-resources and check the OS limit.", 95, "too many open files"),
            rule(EOFException.class, "The data ended early. The file or stream might be cut off.", "Check the file, and restore a backup if it's damaged.", 85),
            rule(java.util.zip.ZipException.class, "That zip, jar or gzip looks corrupted to me.", "I'd replace or regenerate it.", 90),
            rule(CharacterCodingException.class, "The text isn't in the encoding we expected.", "Read and write with the same charset. I'd go with UTF-8.", 90),
            rule(ClosedChannelException.class, "We used a channel that was already closed.", "Check who closes it and when.", 85),
            rule(UnknownHostException.class, "I couldn't resolve that host name.", "Check the spelling and your DNS setup.", 92),
            rule(ConnectException.class, "I couldn't make the network connection.", "Make sure the service is up, then check host, port and firewall.", 90),
            rule(BindException.class, "We couldn't bind to that address or port.", "See if the port's taken, and whether that address is local.", 92),
            rule(SocketTimeoutException.class, "The network call timed out.", "Check how slow the service is and your timeout settings.", 90),
            rule(SocketException.class, "The socket failed or the connection dropped.", "Check the other end and your network stability.", 80),
            rule(SSLException.class, "The TLS handshake or secure connection failed.", "Check certificates, system time and protocol versions. Please don't turn off verification.", 88),
            rule(MalformedURLException.class, "That URL is malformed.", "Check the protocol and format.", 92),
            rule(NotSerializableException.class, "We tried to serialize something that isn't Serializable.", "Implement Serializable, or mark that field transient.", 95),
            rule(InvalidClassException.class, "The saved data doesn't match the current class.", "Check serialVersionUID and migrate the old data.", 90),
            rule(StreamCorruptedException.class, "That serialized data looks corrupted or in the wrong format.", "Check where it came from, and restore a backup if you need to.", 88),
            rule(UncheckedIOException.class, "Some input or output failed.", "The nested IOException is where I'd look.", 65),
            rule(IOException.class, "A file or other I/O operation failed.", "Check the target, permissions and connectivity.", 65),

            rule(SQLException.class, "The database is locked or busy.", "Keep transactions short, close things and don't let writes overlap.", 90, "locked", "busy"),
            rule(SQLException.class, "The query wants a table that isn't there.", "Check your schema and whether setup or migration actually ran.", 92, "no such table"),
            rule(SQLException.class, "The query wants a column that isn't there.", "Compare it with the schema and check your migrations.", 92, "no such column", "unknown column"),
            rule(SQLException.class, "I think your database is corrupted.", "Stop writing, back it up and run an integrity check.", 92, "malformed", "corrupt"),
            rule(SQLException.class, "I couldn't find a JDBC driver for this.", "Include the driver and double-check the JDBC URL.", 92, "no suitable driver"),
            rule(SQLIntegrityConstraintViolationException.class, "The database rejected this because of a constraint.", "Check your unique, foreign key and not-null values.", 90),
            rule(SQLSyntaxErrorException.class, "That SQL statement isn't valid.", "Check the syntax and which SQL dialect your database uses.", 90),
            rule(SQLTimeoutException.class, "The database operation timed out.", "Look for slow queries or locks, and check your timeout settings.", 88),
            rule(SQLException.class, "We broke a database constraint.", "Check your unique, foreign key and not-null values.", 90, "constraint"),
            rule(SQLException.class, "We used a database resource that was already closed.", "Check how long your connections, statements and result sets live.", 88, "closed"),
            rule(SQLException.class, "A database operation failed on us.", "Check the SQL state, error code, connection and statement.", 70),

            rule(SecurityException.class, "A security check blocked this.", "Check permissions, jar signing and protected packages.", 80),
            rule(CloneNotSupportedException.class, "We tried cloning something that doesn't support it.", "Implement Cloneable, or better, write a copy constructor.", 90),
            rule(InternalError.class, "The JVM hit an internal error.", "See if a jar got replaced while running, update Java and restart.", 70),
            rule(AssertionError.class, "An assertion failed, so something we assumed isn't true.", "Check that assumption at the reported line.", 75),

            // my shi starts from here
            // More JVM and runtime issues
            rule(UnknownError.class, "The JVM reported an error it couldn't classify properly.", "I'd check the surrounding logs and Java runtime before changing anything.", 55),
            rule(AssertionError.class, "An assumption in the code turned out to be false.", "Check the assertion and the values reaching that point.", 85),
            rule(OutOfMemoryError.class, "The JVM couldn't allocate enough memory for this operation.", "I'd inspect memory usage and allocation patterns before changing heap settings.", 90, "direct buffer memory"),
            rule(OutOfMemoryError.class, "The JVM ran out of space for native allocations.", "Check native memory usage, direct buffers and thread stacks.", 92, "unable to create native thread"),
            rule(InternalError.class, "Something went wrong inside the JVM itself.", "I'd preserve the logs and investigate the Java version and runtime environment.", 70),

            // More class loading and compatibility issues
            rule(ClassCircularityError.class, "We've got a circular dependency between classes.", "Check the class loading chain and remove the circular dependency.", 95),
            rule(InstantiationError.class, "Java tried to instantiate something that can't be instantiated this way.", "Check whether the runtime class changed from a concrete class to an abstract one.", 90),
            rule(NoSuchMethodError.class, "The method signature doesn't match what the runtime provides.", "Compare the exact method parameters and return type across your compiled dependencies.", 95),
            rule(NoSuchFieldError.class, "The field expected by this code isn't present at runtime.", "Compare the library versions and check whether the field was renamed or removed.", 95),
            rule(UnsupportedClassVersionError.class, "The bytecode version is newer than this Java runtime supports.", "Check the Java version used by the server and the compiler release target.", 98),
            rule(UnsatisfiedLinkError.class, "A native method or library couldn't be linked.", "Check the native library, operating system and architecture.", 90),
            rule(IllegalAccessError.class, "Runtime access rules prevented this code from accessing a member.", "Check visibility changes, module boundaries and dependency compatibility.", 85),

            // More collection and data structure issues
            rule(DuplicateFormatFlagsException.class, "A format string contains duplicate flags.", "Remove the repeated formatting flag.", 95),
            rule(MissingFormatArgumentException.class, "A format string expects an argument that wasn't supplied.", "Count the format specifiers and match them with the supplied arguments.", 95),
            rule(UnknownFormatConversionException.class, "The format string contains a conversion Java doesn't recognize.", "Check the conversion character and use a supported formatter specifier.", 95),
            rule(UnknownFormatFlagsException.class, "The formatter found a flag it doesn't recognize.", "Check the formatting flags for spelling and compatibility.", 95),
            rule(MissingFormatWidthException.class, "A formatting flag needs a width, but none was provided.", "Add the required width to the format specifier.", 95),
            rule(IllegalFormatConversionException.class, "The formatter received a value of the wrong type.", "Match the conversion specifier to the actual argument type.", 95),
            rule(IllegalFormatPrecisionException.class, "The precision in this format string isn't valid.", "Check the precision value and the conversion being used.", 92),
            rule(IllegalFormatWidthException.class, "The requested formatting width isn't valid.", "Check the width value and remove invalid negative widths.", 92),
            rule(FormatFlagsConversionMismatchException.class, "A formatting flag doesn't work with this conversion.", "Use flags supported by the selected conversion.", 95),
            rule(FormatterClosedException.class, "We tried formatting through a Formatter that was already closed.", "Keep the Formatter open while using it, or create a new one.", 95),
            rule(MissingResourceException.class, "Java couldn't find a requested resource or localization entry.", "Check the resource bundle name, key and packaged resource files.", 92),
            rule(InvalidPropertiesFormatException.class, "The properties XML file doesn't appear to be valid.", "Inspect the XML structure and preserve the original before replacing it.", 92),

            // More filesystem issues
            rule(AtomicMoveNotSupportedException.class, "The filesystem doesn't support the atomic move we requested.", "Use a safe fallback move and verify the destination before removing the source.", 92),
            rule(NotDirectoryException.class, "A path component was expected to be a directory, but it wasn't.", "Check each component of the path and verify its actual type.", 95),
            rule(FileSystemLoopException.class, "The filesystem encountered a symbolic link loop.", "Inspect the symbolic links in the path and remove the cycle.", 95),
            rule(FileSystemAlreadyExistsException.class, "The filesystem object already exists.", "Check whether another operation created it first.", 88),
            rule(FileSystemNotFoundException.class, "The requested filesystem provider couldn't be found.", "Check the filesystem provider and whether the required module is available.", 90),
            rule(OverlappingFileLockException.class, "This process tried to acquire a file lock that overlaps one it already holds.", "Check your locking logic and avoid acquiring overlapping locks.", 95),
            rule(FileLockInterruptionException.class, "A thread was interrupted while waiting for a file lock.", "Handle interruption cleanly and check who is cancelling the operation.", 88),
            rule(java.nio.file.NotLinkException.class, "We expected a symbolic link, but the path isn't one.", "Check the path and verify that it actually points to a symbolic link.", 90),
            rule(java.nio.file.DirectoryIteratorException.class, "Something failed while iterating through a directory.", "Inspect the nested I/O exception and check directory access.", 85),

            // More networking issues
            rule(NoRouteToHostException.class, "The network couldn't find a route to the destination.", "Check routing, network availability and the destination address.", 95),
            rule(PortUnreachableException.class, "The destination port couldn't be reached.", "Check whether the destination service is listening and reachable.", 90),
            rule(UnknownHostException.class, "DNS couldn't resolve the hostname.", "Check the hostname and DNS configuration.", 95),
            rule(java.net.http.HttpTimeoutException.class, "The HTTP request took longer than the allowed time.", "Check server response times and timeout settings before considering a retry.", 90),
            rule(java.net.http.HttpConnectTimeoutException.class, "The HTTP connection couldn't be established in time.", "Check the destination host, port and network connectivity.", 92),
            rule(java.net.ProtocolException.class, "The network protocol operation wasn't valid.", "Check the request method, protocol version and connection state.", 85),
            rule(java.net.URISyntaxException.class, "The URI contains something that doesn't follow the expected syntax.", "Check the URI components and encode special characters correctly.", 95),
            rule(java.net.SocketException.class, "The socket connection failed.", "Check the remote endpoint and whether the connection was closed unexpectedly.", 82),
            rule(java.net.UnknownServiceException.class, "The requested network service isn't supported by this connection.", "Check the URL protocol and the connection implementation.", 90),

            // More concurency issues
            rule(java.util.concurrent.CompletionException.class, "A CompletableFuture operation failed.", "Inspect the nested cause and check the completion stages.", 75),
            rule(java.util.concurrent.TimeoutException.class, "An operation didn't finish before its timeout.", "Find the blocking operation and check whether the timeout is reasonable.", 82),
            rule(java.util.concurrent.RejectedExecutionException.class, "The executor refused to accept another task.", "Check whether the executor is shut down or its queue has reached capacity.", 92),

            // More SQL issues
            rule(SQLNonTransientConnectionException.class, "The database connection failed and probably won't recover by itself.", "Check the connection configuration and database availability.", 90),
            rule(SQLRecoverableException.class, "The database reported a recoverable failure.", "Restore or recreate the connection before continuing the operation.", 85),
            rule(SQLTransientException.class, "The database reported a temporary failure.", "Check the SQL state and only retry if the operation is safe to repeat.", 82),
            rule(SQLTransactionRollbackException.class, "The database rolled back the transaction.", "Check transaction conflicts and retry only when the operation is safe.", 90),
            rule(SQLFeatureNotSupportedException.class, "The database driver doesn't support the requested feature.", "Check driver capabilities and use a supported SQL operation.", 92),
            rule(SQLDataException.class, "The database rejected the supplied data.", "Check column types, lengths, ranges and null constraints.", 90),
            rule(SQLInvalidAuthorizationSpecException.class, "The database rejected the supplied authentication or authorization details.", "Check the database account and its permissions.", 92),
            rule(SQLNonTransientException.class, "The database reported a failure that isn't expected to resolve through a simple retry.", "Inspect the SQL state, driver and query before attempting recovery.", 80),

            // More Java API issues
            rule(java.util.MissingResourceException.class, "A required resource bundle or entry is missing.", "Check the resource name, key and packaged files.", 90),
            rule(java.util.ServiceConfigurationError.class, "Java couldn't load or initialize a declared service provider.", "Check META-INF/services, provider classes and their dependencies.", 92),
            rule(java.util.ServiceConfigurationError.class, "A service provider declaration is malformed.", "Inspect the service configuration file and provider class name.", 90)
    );

    public Analysis analyze(String module, IssueType type, Throwable exception, IssueMemory memory) {
        String moduleName = module == null ? "Unknown" : module;
        IssueType issueType = type == null ? IssueType.UNKNOWN : type;
        List<String> evidence = new ArrayList<>();
        String cause = "The exact cause could not be established from the available evidence.";
        String recommendation = "Inspect the exception and surrounding module code before attempting a repair.";
        int confidence = 25;

        if (exception == null) {
            evidence.add("No exception object was supplied.");
            return new Analysis(moduleName, issueType, cause, recommendation, confidence, evidence, false);
        }

        List<Throwable> chain = getExceptionChain(exception);
        String combined = collectText(chain);
        List<Throwable> rootFirst = new ArrayList<>(chain);
        Collections.reverse(rootFirst);
        String location = findRelevantLocation(rootFirst);

        evidence.add("Affected module: " + moduleName);
        evidence.add("Detected issue category: " + issueType);
        evidence.add("Exception chain contains " + chain.size() + " exception(s).");
        evidence.add("Deepest cause: " + rootFirst.get(0).getClass().getName());
        if (!location.isBlank()) evidence.add("Relevant code location: " + location);

        switch (issueType) {
            case NULL_POINTER -> { cause = "A value was accessed while it was null."; recommendation = "Inspect the reported line and verify the objects used there are initialized."; confidence = 65; }
            case ILLEGAL_ARGUMENT -> { cause = "A method received an argument it does not accept."; recommendation = "Check the supplied value, its range and the expected input."; confidence = 70; }
            case IO_ERROR -> { cause = "A file or other input/output operation failed."; recommendation = "Check that the target exists and the server has filesystem access."; confidence = 70; }
            case DATABASE_ERROR -> { cause = "A database operation failed."; recommendation = "Inspect the error message, connection state and SQL operation."; confidence = 70; }
            case CONFIGURATION_ERROR -> {
                cause = "A configuration-related operation failed.";
                recommendation = "Inspect the configuration file and loading error. Preserve the original file before any repair.";
                confidence = 75;
                if (containsAny(combined, "mapping values", "expected '<document", "while parsing", "yaml")) { cause = "The error appears related to YAML parsing or formatting."; recommendation = "Inspect the reported line and column and back up the file before repair."; confidence = 90; }
            }
            case MISSING_DEPENDENCY -> { cause = "A required class or dependency could not be found."; recommendation = "Identify the missing class and check dependency declarations."; confidence = 90; }
            case MODULE_INITIALIZATION -> { cause = "The module failed while being initialized."; recommendation = "Inspect the nested cause and isolate the module only if its failure boundary is known."; confidence = 75; }
            case UNKNOWN -> { cause = "The exception does not match a known diagnostic category."; recommendation = "Review the full stack trace. No automatic repair should be attempted."; confidence = 20; }
        }

        boolean matched = false;
        for (Throwable throwable : rootFirst) {
            Rule rule = findRule(throwable);
            if (rule == null || rule.confidence() < confidence) continue;
            cause = rule.cause();
            recommendation = rule.fix();
            confidence = rule.confidence();
            matched = true;
            evidence.add("Matched diagnostic rule for " + throwable.getClass().getName() + ".");
            break;
        }

        if (containsAny(combined, "timed out", "timeout") && !containsAny(cause, "timed out")) {
            evidence.add("The exception chain contains a timeout indicator.");
            cause += " A timeout may also be involved.";
            confidence = Math.min(95, confidence + 8);
        }

        if (containsAny(combined, "connection refused", "connection reset") && !containsAny(cause, "connection")) {
            evidence.add("The exception message indicates a connection problem.");
            cause += " A connection failure is also indicated.";
            confidence = Math.min(95, confidence + 8);
        }

        if (memory != null) {
            IssueMemory.MemoryEntry previous = memory.find(moduleName, issueType, exception);
            if (previous == null) {
                evidence.add("No matching issue was found in local issue memory.");
            } else {
                evidence.add("This issue has been observed " + previous.getOccurrences() + " time(s), including this occurrence.");
                if (previous.getOccurrences() >= 3) recommendation += " This is recurring; investigate the underlying cause instead of repeatedly retrying recovery.";
                confidence = Math.min(95, confidence + Math.min(10, previous.getOccurrences() * 2));
            }
        }

        boolean knownPattern = (matched || issueType != IssueType.UNKNOWN) && confidence >= 60;
        return new Analysis(moduleName, issueType, cause, recommendation, confidence, evidence, knownPattern);
    }

    private static Rule rule(Class<? extends Throwable> type, String cause, String fix, int confidence, String... patterns) {
        return new Rule(type, cause, fix, confidence, patterns);
    }

    private Rule findRule(Throwable throwable) {
        String message = String.valueOf(throwable.getMessage()).toLowerCase(Locale.ROOT);
        for (Rule rule : RULES) {
            if (rule.type().isInstance(throwable) && (rule.patterns().length == 0 || containsAny(message, rule.patterns()))) return rule;
        }
        return null;
    }

    private List<Throwable> getExceptionChain(Throwable exception) {
        List<Throwable> chain = new ArrayList<>();
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable current = exception; current != null && visited.add(current) && chain.size() < 12; current = current.getCause()) chain.add(current);
        return chain;
    }

    private String collectText(List<Throwable> chain) {
        StringBuilder text = new StringBuilder();
        for (Throwable throwable : chain) text.append(' ').append(throwable.getClass().getName()).append(' ').append(throwable.getMessage() == null ? "" : throwable.getMessage());
        return text.toString().toLowerCase(Locale.ROOT);
    }

    private String findRelevantLocation(List<Throwable> chain) {
        for (Throwable throwable : chain) {
            for (StackTraceElement element : throwable.getStackTrace()) {
                if (element.getClassName().startsWith("org.siddharth.ssmp")) return element.getClassName() + "." + element.getMethodName() + ":" + element.getLineNumber();
            }
        }
        return "";
    }

    private boolean containsAny(String text, String... patterns) {
        for (String pattern : patterns) {
            if (text.contains(pattern)) return true;
        }
        return false;
    }

    private record Rule(Class<? extends Throwable> type, String cause, String fix, int confidence, String[] patterns) {}

    public static final class Analysis {
        private final String module;
        private final IssueType type;
        private final String likelyCause;
        private final String recommendation;
        private final int confidence;
        private final List<String> evidence;
        private final boolean recognizedPattern;

        private Analysis(String module, IssueType type, String likelyCause, String recommendation, int confidence, List<String> evidence, boolean recognizedPattern) {
            this.module = module;
            this.type = type;
            this.likelyCause = likelyCause;
            this.recommendation = recommendation;
            this.confidence = Math.max(0, Math.min(100, confidence));
            this.evidence = List.copyOf(evidence);
            this.recognizedPattern = recognizedPattern;
        }

        public String getModule() { return module; }
        public IssueType getType() { return type; }
        public String getLikelyCause() { return likelyCause; }
        public String getRecommendation() { return recommendation; }
        public int getConfidence() { return confidence; }
        public List<String> getEvidence() { return evidence; }
        public boolean isRecognizedPattern() { return recognizedPattern; }
    }
}