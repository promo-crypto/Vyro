# VYRO STREAM — মডিউল ১+২ সেটআপ

1. Android Studio + JDK 17 + Node 18+ ইনস্টল করুন।
2. নতুন প্রজেক্ট: `npx @react-native-community/cli init VyroStream --package-name com.vyrostream`
3. এই zip-এর ফাইলগুলো প্রজেক্টে কপি/মার্জ করুন:
   - `android/app/src/main/java/com/vyrostream/*.kt` -> একই পাথে
   - `android/app/src/main/AndroidManifest.xml` -> আপনার ম্যানিফেস্টের সাথে মার্জ (permissions + service)
   - `src/` ফোল্ডার -> প্রজেক্ট রুটে
   - `app-gradle-additions.txt` অনুযায়ী Gradle ও MainApplication এডিট করুন
4. `App.tsx` এ `import LiveStudio from './src/screens/LiveStudio'` করে সেটা রেন্ডার করুন।
5. ফোন কানেক্ট করে: `npx react-native run-android`
6. রানটাইমে RECORD_AUDIO ও POST_NOTIFICATIONS পারমিশন দিন (পরবর্তী মডিউলে অটো রিকোয়েস্ট যোগ হবে)।

## টেস্ট চেকলিস্ট
- প্ল্যাটফর্ম ছাড়া START LIVE লক থাকে এবং পারমিশন ডায়ালগ আসে না
- ভুল URL/কী দিলে এরর দেখায়
- সঠিক YouTube RTMP URL + Key দিলে লাইভ শুরু হয়, notification আসে, bitrate দেখায়
- অ্যাপ ব্যাকগ্রাউন্ডে গেলেও স্ট্রিম চলে; Stop বাটন কাজ করে
- ওয়াইফাই বন্ধ করলে auto-reconnect হয়

## জানা সীমাবদ্ধতা (এই ভার্সনে)
- এখন একটি ডেস্টিনেশনে স্ট্রিম হয় (মাল্টি-ডেস্টিনেশনের জন্য রিলে সার্ভার লাগবে)
- RootEncoder ভার্সন/API বিল্ডে না মিললে এরর লগ পাঠান, আমি ঠিক করে দেব
