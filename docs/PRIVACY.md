# Privacy

Duke Line uses Android’s screen-capture prompt to obtain frames for village detection and camera tracking. Its floating circle and route guide use Android’s display-over-apps permission. While the overlay service is ready, Android may show a screen-sharing indicator.

The tracker receives screen frames during target selection and while the guide is active. It analyzes them in memory. At the end of a scan it releases the capture surface and the image buffers. It can use in-memory landmark descriptors to recognize a village seen in the last two minutes. Stopping the overlay clears those descriptors.

The app stores guide preferences on the device. The APK requests no internet permission, account access, microphone access, or accessibility-service permission. The practice board can be used without granting screen capture.

To end a session, hold the floating circle and select **Stop**, or stop the session using Android’s screen-sharing controls.
