
(() => {
    "use strict";

    const menuButton = document.getElementById("menu-toggle");
    const navigation = document.getElementById("main-nav");
    const navLinks = [...document.querySelectorAll(".nav-link")];
    const sections = [...document.querySelectorAll("main section[id]")];

    // ==========================================
    // MOBILE NAVIGATION
    // ==========================================

    if (menuButton && navigation) {
        menuButton.addEventListener("click", () => {
            const isOpen = menuButton.getAttribute("aria-expanded") === "true";

            menuButton.setAttribute("aria-expanded", String(!isOpen));
            navigation.classList.toggle("open", !isOpen);

            menuButton.setAttribute(
                "aria-label",
                isOpen ? "Open navigation" : "Close navigation"
            );
        });

        navLinks.forEach(link => {
            link.addEventListener("click", () => {
                navigation.classList.remove("open");
                menuButton.setAttribute("aria-expanded", "false");
                menuButton.setAttribute("aria-label", "Open navigation");
            });
        });

        document.addEventListener("click", event => {
            if (
                !navigation.contains(event.target) &&
                !menuButton.contains(event.target)
            ) {
                navigation.classList.remove("open");
                menuButton.setAttribute("aria-expanded", "false");
                menuButton.setAttribute("aria-label", "Open navigation");
            }
        });
    }

    // ==========================================
    // ACTIVE NAVIGATION LINK
    // ==========================================

    if (
        "IntersectionObserver" in window &&
        sections.length &&
        navLinks.length
    ) {
        const observer = new IntersectionObserver(
            entries => {
                entries.forEach(entry => {
                    if (!entry.isIntersecting) return;

                    navLinks.forEach(link => {
                        const active =
                            link.getAttribute("href") === `#${entry.target.id}`;

                        link.classList.toggle("active", active);
                    });
                });
            },
            {
                rootMargin: "-28% 0px -58% 0px",
                threshold: 0
            }
        );

        sections.forEach(section => observer.observe(section));
    }

    // ==========================================
    // FOOTER YEAR
    // ==========================================

    const year = document.getElementById("year");

    if (year) {
        year.textContent = new Date().getFullYear();
    }

    // ==========================================
    // COMMUNITY REVIEWS
    // ==========================================

    const reviewForm = document.getElementById("review-form");

    if (!reviewForm) return;

    const ratingInput = document.getElementById("review-rating");
    const ratingButtons = [
        ...document.querySelectorAll("#rating-picker button")
    ];

    const reviewList = document.getElementById("review-list");
    const reviewStatus = document.getElementById("review-status");

    const averageElement = document.getElementById("review-average");
    const countElement = document.getElementById("review-count");
    const summaryStars = document.getElementById("review-summary-stars");

    const showingElement = document.getElementById("review-showing");
    const loadMoreButton = document.getElementById("load-more-reviews");

    const PAGE_SIZE = 5;

    let displayedCount = 0;
    let totalReviews = 0;
    let loading = false;

    // ==========================================
    // CLOUDFLARE TURNSTILE
    // ==========================================

    const TURNSTILE_SITE_KEY = "0x4AAAAAAGCBTiwWfBUDY9PK";

    let turnstileWidget = null;
    let turnstileToken = "";
    let turnstileLoading = null;

    const turnstileContainer = document.createElement("div");
    turnstileContainer.id = "review-turnstile";
    turnstileContainer.className = "review-turnstile";

    const submitButton = reviewForm.querySelector(
        'button[type="submit"]'
    );

    if (submitButton) {
        reviewForm.insertBefore(turnstileContainer, submitButton);
    } else {
        reviewForm.append(turnstileContainer);
    }

    // Load the explicit-render Turnstile API.
    function loadTurnstile() {
        if (window.turnstile) {
            return Promise.resolve();
        }

        if (turnstileLoading) {
            return turnstileLoading;
        }

        turnstileLoading = new Promise((resolve, reject) => {
            const script = document.createElement("script");

            script.src =
                "https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit";

            script.async = true;
            script.defer = true;

            script.onload = () => {
                if (window.turnstile) {
                    resolve();
                } else {
                    reject(new Error("Turnstile failed to initialize."));
                }
            };

            script.onerror = () => {
                reject(new Error("Unable to load Turnstile."));
            };

            document.head.append(script);
        });

        return turnstileLoading;
    }

    // Render the existing dashboard widget.
    async function initializeTurnstile() {
        try {
            await loadTurnstile();

            if (turnstileWidget !== null) return;

            turnstileWidget = window.turnstile.render(
                turnstileContainer,
                {
                    sitekey: TURNSTILE_SITE_KEY,
                    action: "review",
                    theme: "dark",

                    callback: token => {
                        turnstileToken = token;
                    },

                    "expired-callback": () => {
                        turnstileToken = "";

                        reviewStatus.textContent =
                            "Verification expired. Please verify again.";
                    },

                    "error-callback": () => {
                        turnstileToken = "";

                        reviewStatus.textContent =
                            "Verification failed. Please try again.";
                    }
                }
            );

        } catch (error) {
            console.error("Turnstile initialization failed:", error);

            reviewStatus.textContent =
                "Unable to load verification. Please refresh the page.";
        }
    }

    // Obtain a fresh token after every submission attempt.
    function resetTurnstile() {
        turnstileToken = "";

        if (
            window.turnstile &&
            turnstileWidget !== null
        ) {
            window.turnstile.reset(turnstileWidget);
        }
    }

    initializeTurnstile();

    // ==========================================
    // STAR PICKER
    // ==========================================

    function setRating(rating) {
        ratingInput.value = rating;

        ratingButtons.forEach(button => {
            const value = Number(button.dataset.rating);

            button.classList.toggle("selected", value <= rating);
            button.classList.remove("preview");

            button.setAttribute(
                "aria-pressed",
                String(value === rating)
            );
        });
    }

    function previewRating(rating) {
        ratingButtons.forEach(button => {
            const value = Number(button.dataset.rating);

            button.classList.toggle("preview", value <= rating);
        });
    }

    ratingButtons.forEach(button => {
        const rating = Number(button.dataset.rating);

        button.addEventListener("click", () => {
            setRating(rating);
        });

        button.addEventListener("pointerenter", () => {
            previewRating(rating);
        });

        button.addEventListener("focus", () => {
            previewRating(rating);
        });
    });

    const ratingPicker = document.getElementById("rating-picker");

    if (ratingPicker) {
        ratingPicker.addEventListener("pointerleave", () => {
            previewRating(0);
        });

        ratingPicker.addEventListener("focusout", event => {
            if (!ratingPicker.contains(event.relatedTarget)) {
                previewRating(0);
            }
        });
    }

    setRating(5);

    // ==========================================
    // REVIEW SUMMARY
    // ==========================================

    function renderAverageStars(average) {
        if (!summaryStars) return;

        summaryStars.replaceChildren();

        const value = Math.max(0, Math.min(5, Number(average) || 0));

        for (let i = 0; i < 5; i++) {
            const star = document.createElement("span");

            const fill = Math.max(0, Math.min(1, value - i)) * 100;

            star.className = "average-star";
            star.textContent = "★";
            star.style.setProperty("--fill", `${fill}%`);

            summaryStars.append(star);
        }

        summaryStars.setAttribute(
            "aria-label",
            `${value.toFixed(1)} out of 5 stars`
        );
    }

    function updateSummary(data) {
        totalReviews = Number(data.total) || 0;

        const average = Number(data.average) || 0;

        averageElement.textContent = totalReviews
            ? average.toFixed(1)
            : "—";

        countElement.textContent =
            `${totalReviews} approved ${totalReviews === 1 ? "review" : "reviews"}`;

        renderAverageStars(average);
    }

    // ==========================================
    // REVIEW CARDS
    // ==========================================

    function createReviewCard(review) {
        const card = document.createElement("article");
        card.className = "review-card";

        const name = document.createElement("h4");
        name.textContent = review.name;

        const stars = document.createElement("div");
        stars.className = "review-card-stars";

        stars.textContent =
            "★".repeat(review.rating) +
            "☆".repeat(5 - review.rating);

        stars.setAttribute(
            "aria-label",
            `${review.rating} out of 5 stars`
        );

        const comment = document.createElement("p");
        comment.textContent = review.comment;

        const date = document.createElement("time");

        const parsedDate = new Date(review.created_at);

        if (!Number.isNaN(parsedDate.getTime())) {
            date.dateTime = parsedDate.toISOString();
            date.textContent = parsedDate.toLocaleDateString();
        } else {
            date.textContent = "Date unavailable";
        }

        card.append(name, stars, comment, date);

        return card;
    }

    // ==========================================
    // REVIEW PAGINATION
    // ==========================================

    function updatePagination(hasMore) {
        if (showingElement) {
            showingElement.textContent =
                `Showing ${displayedCount} of ${totalReviews} reviews`;
        }

        if (loadMoreButton) {
            loadMoreButton.hidden = !hasMore;
            loadMoreButton.disabled = loading;

            loadMoreButton.textContent = loading
                ? "Loading..."
                : "Load 5 more reviews";
        }
    }

    async function loadReviews(loadMore = false) {
        if (loading) return;

        loading = true;

        if (loadMoreButton) {
            loadMoreButton.disabled = true;
            loadMoreButton.textContent = "Loading...";
        }

        try {
            const offset = loadMore ? displayedCount : 0;

            const response = await fetch(
                `/api/reviews?limit=${PAGE_SIZE}&offset=${offset}`
            );

            if (!response.ok) {
                throw new Error("Unable to load reviews.");
            }

            const data = await response.json();

            if (!Array.isArray(data.reviews)) {
                throw new Error("Invalid review response.");
            }

            updateSummary(data);

            if (!loadMore) {
                reviewList.replaceChildren();
                displayedCount = 0;
            }

            if (!data.reviews.length && displayedCount === 0) {
                const empty = document.createElement("p");

                empty.textContent =
                    "No approved reviews yet. Be the first!";

                reviewList.replaceChildren(empty);
            } else {
                const fragment = document.createDocumentFragment();

                data.reviews.forEach(review => {
                    fragment.append(createReviewCard(review));
                });

                reviewList.append(fragment);
            }

            displayedCount += data.reviews.length;

            updatePagination(Boolean(data.hasMore));

        } catch (error) {
            if (!loadMore) {
                reviewList.textContent =
                    "Reviews are temporarily unavailable.";
            }

            if (loadMoreButton) {
                loadMoreButton.hidden = false;
                loadMoreButton.disabled = false;
                loadMoreButton.textContent = "Retry loading reviews";
            }

            if (showingElement) {
                showingElement.textContent =
                    "Unable to load more reviews.";
            }

        } finally {
            loading = false;

            if (
                loadMoreButton &&
                !loadMoreButton.hidden &&
                loadMoreButton.textContent === "Loading..."
            ) {
                loadMoreButton.disabled = false;
                loadMoreButton.textContent = "Load 5 more reviews";
            }
        }
    }

    if (loadMoreButton) {
        loadMoreButton.addEventListener("click", () => {
            loadReviews(true);
        });
    }

    // ==========================================
    // SUBMIT REVIEW
    // ==========================================

    reviewForm.addEventListener("submit", async event => {
        event.preventDefault();

        const submitButton = reviewForm.querySelector(
            'button[type="submit"]'
        );

        if (!turnstileToken) {
            reviewStatus.textContent =
                "Please complete the verification first.";

            return;
        }

        submitButton.disabled = true;
        reviewStatus.textContent = "Submitting...";

        const payload = {
            name: document.getElementById("review-name").value.trim(),
            rating: Number(ratingInput.value),
            comment: document.getElementById("review-comment").value.trim(),
            website: reviewForm.elements.website.value,
            turnstileToken
        };

        try {
            const response = await fetch("/api/reviews", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify(payload)
            });

            const result = await response.json();

            if (!response.ok) {
                throw new Error(result.error || "Submission failed.");
            }

            reviewForm.reset();
            setRating(5);

            reviewStatus.textContent =
                "Thanks! Your review is awaiting approval.";

        } catch (error) {
            reviewStatus.textContent = error.message;

        } finally {
            resetTurnstile();
            submitButton.disabled = false;
        }
    });

    // ==========================================
    // INITIAL LOAD
    // ==========================================

    loadReviews();
})();

// ==========================================
// BACKGROUND IMAGE CULLING
// ==========================================

const backgroundObserver = new IntersectionObserver(entries => {
    entries.forEach(entry => {
        const el = entry.target;

        if (entry.isIntersecting) {
            el.style.background = el.dataset.originalBackground;
        } else {
            if (!el.dataset.originalBackground) {
                el.dataset.originalBackground =
                    getComputedStyle(el).background;
            }

            el.style.background = "none";
        }
    });
}, {
    rootMargin: "300px"
});

document.querySelectorAll("*").forEach(el => {
    const bg = getComputedStyle(el).backgroundImage;

    if (bg !== "none") {
        el.dataset.originalBackground =
            getComputedStyle(el).background;

        backgroundObserver.observe(el);
    }
});



(() => {
    const carousel = document.getElementById('showcase-carousel');
    if (!carousel) return;

    const images = [...carousel.querySelectorAll('.showcase-image')];

    const stage = document.getElementById('showcase-stage');
    const title = document.getElementById('showcase-title');
    const description = document.getElementById('showcase-description');
    const counter = document.getElementById('showcase-counter');
    const progress = document.getElementById('showcase-progress');

    const previous = document.getElementById('showcase-prev');
    const next = document.getElementById('showcase-next');

    if (!images.length) return;

    let current = Math.max(
        0,
        images.findIndex(image => image.classList.contains('is-active'))
    );

    let timer;
    let touchStartX = 0;
    let touchStartY = 0;

    const reduceMotion = window.matchMedia(
        '(prefers-reduced-motion: reduce)'
    );

    const dots = images.map((image, index) => {
        const button = document.createElement('button');

        button.type = 'button';
        button.className = 'showcase-progress-pill';

        button.setAttribute(
            'aria-label',
            `Show ${image.getAttribute('title') || `image ${index + 1}`}`
        );

        button.addEventListener('click', () => show(index, true));

        progress.appendChild(button);

        return button;
    });

    
function show(index, restartTimer = false) {
    current = (index + images.length) % images.length;

    const previousIndex =
        (current - 1 + images.length) % images.length;

    const nextIndex =
        (current + 1) % images.length;

    images.forEach((image, i) => {
        image.classList.remove(
            'is-active',
            'is-prev',
            'is-next'
        );

        image.setAttribute(
            'aria-hidden',
            i === current ? 'false' : 'true'
        );

        if (i === current) {
            image.classList.add('is-active');
        } else if (i === previousIndex) {
            image.classList.add('is-prev');
        } else if (i === nextIndex) {
            image.classList.add('is-next');
        }
    });

    const active = images[current];

    title.textContent =
        active.getAttribute('title') || `Feature ${current + 1}`;

    description.textContent =
        active.getAttribute('desc') || '';

    counter.textContent =
        `${String(current + 1).padStart(2, '0')} / ${String(images.length).padStart(2, '0')}`;

    dots.forEach((dot, i) => {
        dot.classList.toggle('is-active', i === current);

        dot.setAttribute(
            'aria-current',
            i === current ? 'true' : 'false'
        );
    });

    if (restartTimer) startTimer();
}


    function startTimer() {
        clearInterval(timer);

        if (
            !document.hidden &&
            !reduceMotion.matches &&
            images.length > 1
        ) {
            timer = setInterval(() => {
                show(current + 1);
            }, 15000);
        }
    }

    previous.addEventListener('click', () => show(current - 1, true));
    next.addEventListener('click', () => show(current + 1, true));

    stage.addEventListener('keydown', event => {
        if (event.key === 'ArrowLeft') {
            event.preventDefault();
            show(current - 1, true);
        }

        if (event.key === 'ArrowRight') {
            event.preventDefault();
            show(current + 1, true);
        }
    });

    stage.addEventListener('touchstart', event => {
        touchStartX = event.changedTouches[0].clientX;
        touchStartY = event.changedTouches[0].clientY;
    }, { passive: true });

    stage.addEventListener('touchend', event => {
        const deltaX = event.changedTouches[0].clientX - touchStartX;
        const deltaY = event.changedTouches[0].clientY - touchStartY;

        if (Math.abs(deltaX) > 45 && Math.abs(deltaX) > Math.abs(deltaY)) {
            show(current + (deltaX < 0 ? 1 : -1), true);
        }
    }, { passive: true });

    carousel.addEventListener('mouseenter', () => clearInterval(timer));
    carousel.addEventListener('mouseleave', startTimer);

    carousel.addEventListener('focusin', () => clearInterval(timer));

    carousel.addEventListener('focusout', event => {
        if (!carousel.contains(event.relatedTarget)) startTimer();
    });

    document.addEventListener('visibilitychange', startTimer);
    reduceMotion.addEventListener?.('change', startTimer);

    show(current);
    startTimer();
})();

const blurToggle = document.querySelector('#showcase-blur-toggle');

blurToggle?.addEventListener('change', () => {
    carousel.classList.toggle('blur-enabled', blurToggle.checked);
});


document.addEventListener("DOMContentLoaded", () => {

    const stats = document.querySelectorAll(".digital-number");

    const duration = 1800;

    function animateCounter(element) {

        const target = Number(element.dataset.count);

        if (!Number.isFinite(target)) return;

        const startTime = performance.now();

        function update(currentTime) {

            const progress = Math.min(
                (currentTime - startTime) / duration,
                1
            );

            // Smooth ease-out
            const eased = 1 - Math.pow(1 - progress, 4);

            const value = Math.floor(target * eased);

            element.textContent =
                String(value).padStart(0, "0") + "+";

            if (progress < 1) {
                requestAnimationFrame(update);
            } else {
                element.textContent = target + "+";
            }
        }

        requestAnimationFrame(update);
    }

    const observer = new IntersectionObserver(entries => {

        entries.forEach(entry => {

            if (entry.isIntersecting) {

                animateCounter(entry.target);

                observer.unobserve(entry.target);
            }

        });

    }, {
        threshold: 0.5
    });

    stats.forEach(stat => observer.observe(stat));

});

// PROJECT SWITCHER

document.addEventListener("DOMContentLoaded", () => {
    const switcher = document.getElementById("project-switcher");
    const trigger = document.getElementById("project-switcher-trigger");

    if (!switcher || !trigger) return;

    function setOpen(open) {
        switcher.classList.toggle("open", open);
        trigger.setAttribute("aria-expanded", String(open));
    }

    trigger.addEventListener("click", () => {
        setOpen(!switcher.classList.contains("open"));
    });

    document.addEventListener("click", (event) => {
        if (!switcher.contains(event.target)) {
            setOpen(false);
        }
    });

    document.addEventListener("keydown", (event) => {
        if (event.key === "Escape") {
            setOpen(false);
            trigger.focus();
        }
    });

    switcher.querySelectorAll(".project-option").forEach(option => {
        option.addEventListener("click", () => {
            setOpen(false);
        });
    });
});