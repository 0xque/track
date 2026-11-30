# Querencia Mobile in Track

The app drawer is the first Track surface to use the native pull action. This uses
Compose and Track's existing type, color, and spacing. It does not vendor the web
library or change the Android app's existing license.

**Pull action.** The labeled button works by touch, keyboard, or TalkBack. A
vertical pull on that same button gives a progress cue and activates only when
released past the native touch slop and a 32 dp directional threshold. A short
pull, wrong-way pull, reversal, or cancellation never invokes the action. Avoid
attaching the gesture to an entire scroll container. The app list should keep
its own scroll behavior, and the OS retains control of Back.

## Device smoke

On a phone with gesture navigation and again with three-button navigation:

1. Open the app drawer, tap **Close drawer**, and reopen it.
2. Pull down from **Close drawer** and release after the indicator fills. It should
   close once. Pull a short distance, drag upward, and reverse a long pull before
   releasing; those should leave the drawer open.
3. Scroll the app grid, search for an installed app, and use the keyboard's Go
   action. Search and launch should behave as before. Pressing Android Back
   should still dismiss the drawer.
4. Use TalkBack to locate the **App drawer** heading and activate **Close
   drawer**. Then repeat at the largest supported font size and with animations
   disabled.

This patch changes drawer presentation and dismissal only; it does not change
Android pairing, queued writes, the focus timer, app launch, or data storage.
