# Installation
The installation is quite straightforward. But because this is a starter plugin, this installation guide includes the ways of setting up your server from scratch. Very simple. If you already have a third party server service provider, skip to

## Obtaining the server jar
Basically, you aren't going to setup the server with a click of a button. It isn't that easy! What you are going to do instead is download a java jar file which is basically an executable which is basically your server. It extracts itself into different files and folders you will be requiring later. But, this isn't going to be the **Official Minecraft Server Jar**, Instead it is going to be either a Paper, Spigot, Purpur or Bukkit jar. 
Hence, Choose your platform, download your jar, and put it in a folder: 

### Newer versions 
[Modrinth - Updates are thrid here...](https://modrinth.com/plugin/siddys-simple-plugin)<br>
[CurseForge - Updates are fourth here](https://www.curseforge.com/minecraft/bukkit-plugins/siddys-simple-plugin)<br>
[Hangar - Updates are fifth here](https://hangar.papermc.io/SiddharthC0/SiddysSimplePlugin)<br>
[GitHub - Updates are first here (Hence recommended)](https://github.com/SiddharthC0/siddys-simple-plugin)<br>
[Releases (Main website) - Updates are second here](https://siddys-simple-plugin.siddy.workers.dev/releases.htm)<br>

## Setting up the server
Once you've got the server jar, go to the directory where you downloaded the .jar file, and execute it. Don't worry, you're not going to see stuff for a while, thats ok, because its just extracting resources. Just wait till the *eula.txt* file pops that. Once that pops up, the javaw will auto-close and now we require changes in that file. That file should have a `eula=false`. Set it to `eula=true` and save the file.
Now, you have to start the server for the first time. Open a terminal / use `cd` to focus the directory in your terminal and run this command:
```
java -Xms2G -Xmx4G -jar server.jar nogui
```
:::tip
You can actually configure the amount of RAM alloted to the server by changing the variable `-Xmx4G` with the ram in GBs. For example, `-Xmx8G` means your server can use a maximum of 8GB RAM. 
:::
## Installing the plugin
Now comes the important part. This is the part where we actually install the plugin into the server. Its very easy. Just get the jar and put it in the plugins folder which is generated automatically upon first launch beside the *server.jar*. [Download the plugin jar here](https://modrinth.com/plugin/siddys-simple-plugin#download)

Now, the next step is putting the plugin jar in the **plugins** folder. That will allow the server to identify the plugin. Once everything is set up, run the server again through 
```
java -Xms2G -Xmx4G -jar server.jar nogui
```
:::tip
Final testing, just do `/plugins` in the terminal window and check if the plugin list contains `SiddysSimplePlugin`. If it does, the plugin has loaded!
:::