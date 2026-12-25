# AI वॉयस असिस्टेंट (Native Android Kotlin)

यह एक आधुनिक Native Android (Kotlin + Jetpack Compose + Material 3) ऐप प्रोजेक्ट है।

## मुख्य विशेषताएं
1. **वॉयस कमांड**: `SpeechRecognizer` और `TextToSpeech` (`hi-IN` / `en-IN`) द्वारा आवाज से कमांड प्रोसेसिंग।
2. **एक्सेसिबिलिटी कंट्रोल**: `AssistantAccessibilityService` द्वारा स्क्रीन नियंत्रण और डिवाइस फीचर्स (कैमरा, कैलेंडर, कॉल, SMS)।
3. **AI क्षमताएं (Gemini API)**:
   - वॉयस/टेक्स्ट से कोड जनरेशन
   - वीडियो जनरेशन स्क्रिप्ट व प्रॉम्प्ट स्टूडियो
   - ऑटोमेटेड APK जनरेशन के लिए GitHub Actions वर्कफ़्लो
4. **सुरक्षा और कस्टमाइज़ेशन**:
   - थीम कंट्रोल (Dark / Light / System)
   - वॉयस ऑथेंटिकेशन पासफ़्रेज़
   - सुरक्षा फोटो टॉगल
   - गुप्त ऐप एक्सेस वॉल्ट
5. **API इंटीग्रेशन**: सेटिंग्स स्क्रीन में अपनी **Gemini API Key** जोड़ने और सेव करने का विकल्प।

## GitHub Actions से APK कैसे बनाएं
1. इस फ़ोल्डर को अपने GitHub रिपॉजिटरी पर पुश करें।
2. GitHub के **Actions** टैब में **Build Android APK** वर्कफ़्लो अपने आप चलेगा।
3. बिल्ड पूरा होने पर **Artifacts** से `ai-voice-assistant-debug-apk` (`app-debug.apk`) डाउनलोड करके अपने फोन में इंस्टॉल करें।
