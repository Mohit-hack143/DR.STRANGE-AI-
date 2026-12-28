# 🧙 DR STRANGE AI – AI Voice Device Control Assistant

<p align="center">
  <b>Your Voice. Your Commands. Your Personal AI.</b>
</p>

**DR STRANGE AI** is an intelligent, next-generation AI voice assistant designed to make smartphone interaction smarter, faster, and easier. It enables users to interact with their devices using natural voice commands in **Hindi and English**.

With DR STRANGE AI, users can launch applications, navigate their devices, access supported phone settings, and perform everyday tasks through voice commands.

🎙️ Simply say **"Hey DR STRANGE"** (when custom wake-word support is implemented and enabled) to experience a smarter way to control your smartphone.

---

## ✨ Key Features

- 🎤 AI-powered voice assistant.
- 🌐 Hindi and English language support.
- 📱 Smart application launching and navigation.
- 📞 Voice commands for calling and messaging.
- 👆 Touch gestures, scrolling, and swiping on supported Android devices.
- ⚙️ Quick access to phone settings.
- 🧠 Intelligent voice command recognition.
- 🔊 Speech recognition and voice interaction.
- 🔐 Permission-based and privacy-conscious functionality.
- 📲 Android and iOS development support.

## 🎯 Our Vision

Our mission is to create an advanced personal AI assistant that understands human commands and makes everyday smartphone tasks effortless.

DR STRANGE AI aims to combine voice-based interaction, intelligent automation, and smart device control into one powerful assistant.

## 🛠️ Technology Stack

| Technology | Purpose |
|---|---|
| Kotlin | Android Development |
| Jetpack Compose | Android UI |
| Swift | iOS Development |
| SwiftUI | iOS UI |
| Speech Recognition APIs | Voice Recognition |
| Accessibility Services | Android Device Interaction |
| GitHub | Source Code Management |
| GitHub Actions | Automated APK Building |

## 📥 Download DR STRANGE AI

### Option 1 – Direct APK Download

Download the latest Android application from GitHub Releases.

1. Open the DR STRANGE AI GitHub repository.
2. Navigate to the **Releases** section.
3. Select the latest version.
4. Find the APK file under **Assets**.
5. Click the APK file to download it.
6. Open the downloaded APK on your Android device.
7. Allow installation from this source if prompted.
8. Install and launch DR STRANGE AI.

**Note:** Direct APK downloads will become available after an Android APK has been successfully built and uploaded to GitHub Releases.

### Option 2 – Download Source Code

1. Open the GitHub repository.
2. Click the green **Code** button.
3. Select **Download ZIP**.
4. Extract the downloaded ZIP file.
5. Open the project using Android Studio.

## 💻 Android Setup Guide

### Requirements

- Windows, macOS, or Linux computer.
- Android Studio.
- Android SDK.
- JDK 17 or compatible bundled Android Studio JBR.
- Android phone or emulator.
- USB cable for physical device testing.

### Step 1 – Install Android Studio

Download Android Studio:

https://developer.android.com/studio

Install Android Studio and complete the initial SDK setup.

### Step 2 – Download the Project

1. Open the DR STRANGE AI GitHub repository.
2. Click **Code → Download ZIP**.
3. Extract the downloaded ZIP.
4. Locate the `android` folder.

### Step 3 – Open the Android Project

1. Launch Android Studio.
2. Click **Open**.
3. Select the extracted `android` folder.
4. Wait for Gradle Sync to complete.
5. Resolve any missing SDK or Gradle requirements.

### Step 4 – Connect Your Android Device

1. Open your phone's Settings.
2. Enable Developer Options.
3. Enable USB Debugging.
4. Connect your phone to your computer.
5. Allow the USB debugging permission prompt.

### Step 5 – Run DR STRANGE AI

1. Open the project in Android Studio.
2. Select your connected Android device.
3. Click the **Run ▶** button.
4. Wait for installation.
5. Open DR STRANGE AI on your phone.
6. Grant the required permissions.

### Step 6 – Enable Accessibility Service

For supported Android device-control features:

1. Open Android Settings.
2. Navigate to Accessibility.
3. Find DR STRANGE AI under installed services.
4. Enable its Accessibility Service.
5. Review and approve the permission.

## 📦 Build Your Own APK

Generate an Android APK using Android Studio.

1. Open the Android project.
2. Select **Build** from the top menu.
3. Choose **Build Bundle(s) / APK(s)**.
4. Click **Build APK(s)**.
5. Wait for the build process to complete.
6. Locate the generated APK.

Default debug APK location:

`android/app/build/outputs/apk/debug/app-debug.apk`

For public distribution, generate a properly signed release APK.

## 🚀 GitHub Releases – Publish Your APK

To make DR STRANGE AI available for direct download:

1. Open your GitHub repository.
2. Navigate to **Releases**.
3. Click **Create a new release**.
4. Create a version tag, for example `v1.0.0`.
5. Enter the release title:

   `DR STRANGE AI Android App v1.0.0`

6. Add release notes describing new features.
7. Upload the APK under **Attach binaries**.
8. Click **Publish release**.

Users can then download the APK directly from the Releases section.

## 🍎 iOS Setup Guide

iOS development requires a Mac with Xcode.

1. Install Xcode from the Mac App Store.
2. Download the project source code.
3. Create a new SwiftUI iOS project.
4. Add the supplied Swift source files.
5. Configure microphone and speech-recognition permissions.
6. Select an iPhone or simulator.
7. Build and run the application.

**Important:** iOS has restrictions on background listening and system-wide device control. DR STRANGE AI will use supported Apple features, Siri Shortcuts, and permitted integrations.

## 🔮 Future Development

Planned features include:

- Custom "Hey DR STRANGE" wake-word detection.
- Always-on listening where platform permissions allow.
- Advanced AI conversations.
- Improved Hindi and English voice recognition.
- Smart device automation.
- Personalized voice commands.
- Expanded Android accessibility controls.
- Better iOS integration.

## 🔒 Privacy & Permissions

DR STRANGE AI is designed with user consent and privacy in mind.

- Microphone access is used for voice interaction.
- Accessibility permission is required for supported Android device-control actions.
- Permissions remain under user control.
- No hidden recording or unauthorized device access is intended.

## ⚠️ Important Notes

- The current starter implementation uses manual voice activation.
- Custom always-on wake-word detection requires additional development.
- Android device-control features depend on Accessibility permissions and device compatibility.
- iOS does not permit unrestricted third-party system-wide control.
- Features may vary depending on operating-system versions and device manufacturers.

## 👨‍💻 Contributing

Contributions, suggestions, and improvements are welcome.

1. Fork this repository.
2. Create a new feature branch.
3. Make your changes.
4. Submit a Pull Request.

## 📄 License

This project is currently under development. A formal open-source license should be added before redistribution.

---

<p align="center">

### 🧙 DR STRANGE AI

**Your Voice. Your Commands. Your Personal AI.**

Built with ❤️ to make technology smarter, simpler, and more accessible.

</p>
