# گزارش اصلاح خطای Build — نسخه 1.5

## خطاهای گزارش‌شده در GitHub Actions
- `Unresolved reference: Call` در `ExtraFeatures.kt`
- `Unresolved reference: PersianCalendar` در `MainActivity.kt` و `ExtraFeatures.kt`

## اصلاحات انجام‌شده
1. آیکون تماس با import صریح `androidx.compose.material.icons.filled.Call` و استفاده از `Icons.Filled.Call` اصلاح شد.
2. وابستگی به `android.icu.util.PersianCalendar` حذف شد؛ این کلاس در Android API مورد استفاده پروژه قابل resolve نبود.
3. تبدیل تاریخ میلادی به شمسی با تابع `gregorianToJalali` اضافه شد و `persianToday()` اکنون تاریخ شمسی را از تاریخ محلی دستگاه محاسبه می‌کند.
4. اعتبارسنجی تاریخ شمسی با تبدیل رفت‌وبرگشت شمسی-میلادی انجام می‌شود تا روزهای نامعتبر پذیرفته نشوند.
5. نسخه برنامه به `1.5` و `versionCode` به `6` افزایش یافت.

## بررسی انجام‌شده
- تمام ارجاع‌های `PersianCalendar` و `android.icu` از سورس حذف شدند.
- مسیر تبدیل تاریخ با چند تاریخ مرجع از جمله 2027-01-01 و 2024-03-20 بررسی محاسباتی شد.
- ساخت APK در این محیط اجرا نشده است؛ تأیید نهایی کامپایل باید با اجرای GitHub Actions انجام شود.
