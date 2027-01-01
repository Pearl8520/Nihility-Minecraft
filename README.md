# Nihility Minecraft

This is the Minecraft plugin for my Discord bot, [Nihility](https://nihility.app). It links your Minecraft chat with a channel in your Discord server.

**Not released yet, so there's nothing to download for now.**

## Features

- Minecraft chat gets sent to Discord, and Discord messages get sent to Minecraft
- Join and leave messages
- Deaths and advancements
- A message when the server starts or stops

You can turn off anything you don't want in the config.

If you only want to show in Discord if your server is online and who's playing, you don't need the plugin. Nihility can do that with just your server address.

## Requirements

- Paper, Spigot or Purpur, 1.16.5 or newer
- Java 11 or newer
- Nihility in your Discord server

No Fabric, Forge or vanilla support for now.

I tested it on Paper 1.16.5, 1.21.4, 26.1 and 26.4.1. It should work the same on Spigot and Purpur, but I haven't tested those myself. On versions older than 1.19 the names of advancements can be a little different from the ones in game.

New Minecraft versions don't need a new version of the plugin most of the time. There's an automatic test every week on the newest version, so I know when something breaks.

## How to set it up

1. Run `/guild-settings` in your Discord server and go to Server Management, then Minecraft
2. Add your server and pick a chat channel, then press Get Plugin Code
3. Get the plugin from Releases and put it in your `plugins` folder
4. Start the server once so it makes the config, then stop it
5. Paste your code in `plugins/Nihility/config.yml` and start the server again

You'll see "Connected to Nihility." in your console when it works. If you change something in the config later, restart the server.

Keep the code to yourself. If someone else gets it they can send messages to your channel. You can make a new one in the same menu and the old one stops working.

## Is it safe?

I get that installing a random plugin is a bit sketchy, so all the code is here for you to look through. Everything that uses the internet is in [one file](src/main/java/app/nihility/minecraft/NihilityClient.java).

It only sends player names, chat and the messages listed above. It doesn't send IPs, commands or private messages, and it can't run commands on your server. You also don't have to open any ports or give me any passwords.

Chat that not everyone can see, like party or staff chat, isn't sent either. If normal messages are missing because your players use `/ignore`, turn off `only-public-chat` in the config.

## Something broken?

Make an issue here with your server version and the error from your console.
