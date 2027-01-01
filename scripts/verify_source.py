#!/usr/bin/env python3
"""Static regression checks for HamMasir source. Does not replace Android build/device tests."""
from pathlib import Path
import re, sys, zipfile, tempfile, xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
main = (root/'app/src/main/java/ir/rahvar/app/MainActivity.kt').read_text(encoding='utf-8')
extra = (root/'app/src/main/java/ir/rahvar/app/ExtraFeatures.kt').read_text(encoding='utf-8')
excel = (root/'app/src/main/java/ir/rahvar/app/ExcelExport.kt').read_text(encoding='utf-8')
manifest = (root/'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8')
checks = []
def check(name, condition, detail=''):
    checks.append((name, bool(condition), detail))

check('صفحه شروع رهسپار', 'mutableStateOf("رهسپار")' in main)
check('گزینه خودرو در منو نیست', '"خودروها"' not in main and '"خودرو"' not in main)
check('سوابق تغییرات از UI حذف شده', 'AuditScreen(' not in main and '"سوابق تغییرات"' not in main)
check('رانندگان برتر در منو و صفحه وجود دارد', '"رانندگان برتر"' in main and 'sortedBy { it.second }' in main)
check('صفحه گزارش و رانندگان برتر اسکرول دارند', 'setOf("گزارش‌ها", "رانندگان برتر", "ثبت روزانه")' in main and 'Modifier.verticalScroll(rememberScrollState())' in main)
check('صفحه ثبت روزانه اسکرول دارد', '"ثبت روزانه")) Modifier.verticalScroll' in main)
check('صفحه رهسپار تماس راننده دارد', 'Intent.ACTION_DIAL' in main and 'Icons.Default.Call' in main)
check('وضعیت‌های خودکار و مدت‌ها در کد تعریف شده', all(x in main for x in ['"داخل سایت"->15','"رفت‌وبرگشت کرمان"->120','"رفت‌وبرگشت بردسیر"->45']))
check('مأموریت تاریخ قابل ویرایش و کیلومتر دارد', 'تاریخ شمسی (قابل ویرایش' in main and 'کیلومتر طی‌شده' in main and 'isValidJalaliDate(missionDate)' in main)
check('ورودی کیلومتر فقط در مأموریت نمایش داده می‌شود', 'if(kind=="مأموریت")' in main and 'kmText' in main)
check('انتخاب‌گر جست‌وجوی نام و مشخصات دارد', 'personMatchesQuery' in main and 'PopupProperties(focusable = false)' in main)
check('چیدمان رفت اسکرول دارد', 'fun MorningLayoutScreen' in extra and 'Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()))' in extra)
check('ظرفیت حداکثر سه نفر در چیدمان رفت کنترل می‌شود', 'current.size < 3' in extra)
check('برنامه هفتگی شنبه تا چهارشنبه وجود دارد', 'weekdayNames = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه")' in extra)
check('چیدمان برگشت مستقل از تاریخ و دارای فهرست باقی‌مانده است', 'assignments.filter{it.date==normalizedDate}' in extra and 'filterNot{it in assigned}' in extra)
check('چیدمان برگشت اسکرول دارد', 'fun ReturnLayoutScreen' in extra and 'Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()))' in extra)
check('ناهار اسکرول دارد', 'fun LunchScreen' in extra and 'Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()))' in extra)
check('سه مسیر ناهار در صفحه دیده می‌شوند', all(x in extra for x in ['ناهار اداری','ناهار مشیز','ناهار بردسیر']))
check('پیشنهاد چرخشی ناهار از هفته قبل و ماه استفاده می‌کند', 'previousSameWeekday' in extra and 'monthRecords.count' in extra)
check('ناهار سابقه را هم ویرایش و هم حذف می‌کند', 'editingRecordId' in extra and 'ذخیره ویرایش ناهار' in extra and 'onSave(records-r)' in extra)
check('یادآوری اسکرول واحد دارد و LazyColumn تو در تو ندارد', 'fun RemindersScreen' in extra and 'Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()))' in extra and 'LazyColumn' not in extra[extra.find('fun RemindersScreen'):extra.find('fun scheduleReminder')])
check('یادآوری پس از reboot بازیابی می‌شود', 'ACTION_BOOT_COMPLETED' in extra and 'loadReminders(prefs)' in extra)
check('خروجی XLSX با FileProvider پیاده شده', 'ZipOutputStream' in excel and 'FileProvider.getUriForFile' in excel)
check('ستون عددی Excel پشتیبانی می‌شود', 'value.toDoubleOrNull()' in excel and 'append("<c r=\\"$ref\\"><v>$value</v></c>")' in excel)
check('FileProvider در manifest تعریف شده', 'androidx.core.content.FileProvider' in manifest and 'android:grantUriPermissions="true"' in manifest)
check('مجوز راه‌اندازی مجدد برای یادآوری وجود دارد', 'RECEIVE_BOOT_COMPLETED' in manifest)
check('ذخیره داده با کلید قبلی حفظ شده', 'getSharedPreferences("rahvar_data_v2"' in main)
check('فیلد خودرو در UI نمایش داده نمی‌شود و فیلد مدل قدیمی حفظ شده', 'data class Entry' in main and 'vehicle' in main and not re.search(r'TextField[^\n]*vehicle|label\s*=\s*\{Text\([^)]*خودرو', main))

check('حالت روشن/تاریک/پیروی از گوشی ذخیره می‌شود', 'ui_theme' in main and 'darkColorScheme' in main and 'پیروی از ظاهر گوشی' in main)
check('منوی پایین و منوی بیشتر هم‌زمان وجود دارند', 'NavigationBar' in main and 'moreItems=listOf' in main and 'پشتیبان‌گیری' in main and 'تنظیمات' in main)
check('پشتیبان‌گیری با SAF و JSON پیاده شده', 'ActivityResultContracts.CreateDocument' in main and 'exportPreferences(prefs)' in main and 'application/json' in main)
check('بازیابی فایل پشتیبان با تأیید و اعتبارسنجی انجام می‌شود', 'ActivityResultContracts.OpenDocument' in main and 'pendingBackup' in main and 'restorePreferences(prefs' in main and 'data.length() > 0' in main)
check('پشتیبان‌گیری داده‌ها را با نوع اصلی نگه می‌دارد', 'string_set' in main and 'putBoolean' in main and 'putLong' in main and 'putFloat' in main)
check('چیدمان رفت انتخاب چندمسافره با برچسب قابل حذف دارد', 'weeklyPassengerNames' in extra and 'passengerNames' in extra and 'FilterChip(selected=true' in extra and 'مسافران انتخاب‌شده' in extra)
check('پنجشنبه/جمعه افزودن نام دستی دارد', 'نام آزاد برای پنجشنبه/جمعه' in extra and 'افزودن نام دستی' in extra)
check('وضعیت رهسپار آیکون واقعی دارد', 'leadingIcon={Icon(when(status)' in main)

failed = [x for x in checks if not x[1]]
for name, ok, detail in checks:
    print(('PASS' if ok else 'FAIL') + ' | ' + name + ((' | '+detail) if detail else ''))
print(f'\nنتیجه: {len(checks)-len(failed)}/{len(checks)} بررسی ایستا قبول شد.')
if failed:
    sys.exit(1)
