# Audio Server for Android

Requirement: Android 10 or later.

This app capture system audio and runs server in the local network for streaming.

<img src="images/app.png" height="450" alt="img1">

You should be connected to wifi network or create wifi access point so other devices can connect to the server.

You can set media volume to 0 on your phone and it will still capture whatever is playing.

Dim Screen option makes screen black and sets brightness level to minimum.
When testing on MT6762 android 10 phone, audio becomes glitchy after I lock screen, so I added this option to save battery life.
On another device audio is fine regardless if screen is locked or not tho, so I assume it's some system limitation.

As example, you can connect to the server using LCG Jukebox app on symbian phone and listen to whatever your android phone is playing.

![img2](images/lcg.png)