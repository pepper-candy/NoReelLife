# NoReelLife

NoReelLife is an Android app that helps you use Instagram for a limited time without sliding into Reels. You choose how long a session lasts, start it, and Instagram opens. A timer stays on the screen. When the time is up, NoReelLife comes back to the front.

It cannot force-stop Instagram or any other app. Those apps may keep running in the background.

This first release is meant for installing the APK from GitHub and trying it on a phone.

## Instagram sessions

On the start screen you set the session length, then choose what this session allows:

- Stories
- DMs
- Reels

Tap **Start session** to begin. Instagram opens, and the overlay timer runs for the length you chose.

During an Instagram session, NoReelLife can:

- Cover the home-feed posts with a black overlay. It does **not** block the home feed or lock you out of Instagram.
- Show a warning on screens that look like Reels (and on other screens you turned off). The warning has **Dismiss** and **Return**. Return presses Back once. It does not force-stop Instagram.
- Hide bait Instagram notifications, while keeping useful ones such as DMs if that setting is on.

**Inception** is a log of bait notifications that were hidden.

**Settings** holds the extra rules, including Snapshots (a debug snapshot flag you can tap during a session).

## Other apps

Below Inception and Settings there is an **Other apps** button.

1. Tap **Other apps**.
2. Pick any launchable app installed on the phone. Each row shows the app’s name and icon. You can search the list.
3. Back on the start screen, that app’s icon and name are shown.
4. Tap **Start app session**. The same duration you already chose is used, and that app opens.

An other-app session is **only the overlay timer**. It does not use Instagram screen detection, Reels warnings, the home-feed cover, or notification hiding.

When the timer ends, NoReelLife opens again. It does not force-stop the other app.

## Permissions the phone needs

A session can start even if some of these are off. Each feature only works if its own permission is on.

- **Accessibility.** Lets NoReelLife read the Instagram screen so it can tell home feed, Stories, DMs, and Reels apart, and show the warning. Needed for Instagram session controls, not for a timer-only other-app session.
- **Notification access.** Lets NoReelLife hide bait Instagram notifications during an Instagram session. Inception uses this too.
- **Display over other apps (overlay).** Lets NoReelLife draw the timer and the home-feed cover. Turn this on if you want to see the timer while you are in Instagram or another app.
- **Notifications (session notice).** Lets NoReelLife show its own “session running” notice. This is not Instagram’s notifications.

On Vivo phones, also turn on Autostart and unrestricted battery for NoReelLife so the timer is less likely to be killed.

## How to install the APK from a GitHub release

1. On your phone, open the repository’s **Releases** page: [https://github.com/pepper-candy/NoReelLife/releases](https://github.com/pepper-candy/NoReelLife/releases).
2. Open the latest release and download the `.apk` file.
3. If Android asks, allow your browser or Files app to install unknown apps.
4. Open the downloaded APK and install NoReelLife.
5. Open the app, tap **Permissions**, and turn on the ones you want before you start a session.

If you already had an older build installed, you can install this one over it as long as it is signed the same way. This first test APK is a **debug** build unless the release notes say otherwise.

## What this app does not do

- It does not block the Instagram home feed.
- It does not force-stop Instagram or other apps when time is up.
- It does not copy Instagram’s camera logo or wordmark. The launcher icon is an original timer on a warm purple–pink–orange–yellow gradient.
