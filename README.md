# تطبيق تحكم الراوتر (Router Control)

تطبيق أندرويد أصلي (**Kotlin + Jetpack Compose + Material 3**) للتحكم في راوترات **WE / Huawei / ZTE**، مع واجهة عربية كاملة (**RTL**) ودعم اللغة الإنجليزية (**LTR**).

## الراوترات المدعومة
- **Huawei / WE:** `DG8045`، `HG633`، `HG630 V2` (بروتوكول REST JSON مع `csrf_param` / `csrf_token` وتشفير SHA-256)
- **ZTE / WE:** `ZXHN H168N`، `H188A` (واجهة Lua/XML الحديثة مع `_sessionTOKEN`)، و `H108N` (واجهة `getpage.gch`)
- **وضع الكشف التلقائي (Auto Detect):** يفحص صفحة الراوتر تلقائياً لتحديد الموديل
- **وضع التجربة (Demo Mode):** محاكي كامل لراوتر `WE Huawei DG8045` لتجربة كل الشاشات والخصائص بدون راوتر فعلي
- **صفحة الراوتر المدمجة (Web Admin):** WebView مدمج كحل بديل لأي إصدار سوفتوير يمنع أحد أوامر الـ API

## المميزات
1. **لوحة التحكم (الرئيسية):** حالة الراوتر والخط، عنوان WAN IP، مدة التشغيل، سرعة التحميل والرفع، عدد الأجهزة المتصلة والمحظورة، استهلاك الباقة، ومعلومات اتصال الهاتف بالواي فاي، وإجراءات سريعة.
2. **الأجهزة المتصلة:** بحث وفلاتر (`الكل` / `2.4GHz` / `5GHz` / `LAN` / `محظور`)، تسمية مخصصة للأجهزة، نسخ IP/MAC، حظر/فك حظر فوري، وتحديد السرعة (Bandwidth / QoS) للتحميل والرفع.
3. **إعدادات الواي فاي:** إدارة شبكتي `2.4 GHz` و `5 GHz`، تفعيل/إيقاف الشبكة، تغيير الاسم وكلمة المرور مع مؤشر قوة الباسورد، إخفاء الشبكة، اختيار القناة وعرض النطاق، و**مشاركة الشبكة بكود QR حقيقي** (ZXing).
4. **بيانات الخط والفحص:** سرعة المزامنة الحالية وأقصى سرعة يتحملها الخط، `SNR Margin` مع تقييم جودة الخط، `Attenuation`، `Output Power`، أخطاء `CRC/FEC`، **أداة Ping حقيقية** مع رسم بياني، متابعة استهلاك الباقة الشهرية وتصفير العداد المحلي، وفحص أجهزة الشبكة المحلية (LAN Scan).
5. **الإعدادات والأمان:**
   - حفظ كلمة مرور الراوتر مشفرة باستخدام **Android Keystore (AES-256-GCM)**
   - تبديل اللغة لحظياً (**العربية RTL / English LTR / تلقائي**)
   - تبديل المظهر (**النظام / داكن / فاتح**)
   - تخصيص الباقة الشهرية والتحديث التلقائي

## هيكل المشروع
```text
app/src/main/java/com/wecontrol/router/
├── data/
│   ├── driver/        # DemoRouterDriver, HuaweiDriver, ZteDriver, RouterDriver
│   ├── local/         # CryptoHelper (Keystore AES-GCM), PreferencesStore (DataStore)
│   ├── model/         # جميع نماذج البيانات
│   ├── network/       # HttpClientFactory, RouterDetector, NetworkDiagnostics
│   └── repository/    # RouterRepository
└── ui/
    ├── components/    # عناصر UI قابلة لإعادة الاستخدام + الرسوم البيانية + QR
    ├── navigation/    # AppNavigation (5 تبويبات + Dialogs)
    ├── screens/       # Login, Dashboard, Devices, Wifi, LineStats, Settings, WebAdmin
    ├── state/         # MainViewModel
    └── theme/         # Theme.kt (Material 3 Light/Dark)
```

## طريقة التشغيل والبناء (Build)
المشروع جاهز لفتحه مباشرة في **Android Studio (Ladybug 2024.2 أو أحدث)**:
1. افتح المجلد `d:\Ai Tools\RouterControl` في Android Studio.
2. انتظر انتهاء Gradle Sync (تأكد من وجود JDK 17 و Android SDK 35).
3. وصل هاتفك أو شغّل محاكي Android واضغط **Run ▶**.

### ملاحظة بخصوص إصدارات سوفتوير الراوتر
بعض تحديثات السوفتوير من شركات الإنترنت (مثل WE) قد تُقيّد بعض نقاط الـ API الداخلية (مثل تعديل QoS أو قراءة كلمات مرور الواي فاي) أو تستخدم مصادقة SCRAM. في هذه الحالة يمكنك استخدام زر **صفحة الراوتر (Web Admin)** المدمج داخل التطبيق مباشرة.
