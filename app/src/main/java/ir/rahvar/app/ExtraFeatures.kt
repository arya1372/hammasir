package ir.rahvar.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DayPlan(val date: String, val driver: String, val passengers: List<String>)
data class WeeklyPlan(val weekday: Int, val driver: String, val passengers: List<String>)

fun loadWeeklyPlans(p: android.content.SharedPreferences): List<WeeklyPlan> = try {
    val a = JSONArray(p.getString("weekly_plans", "[]"))
    (0 until a.length()).mapNotNull { i -> val o=a.optJSONObject(i) ?: return@mapNotNull null; val pa=o.optJSONArray("passengers") ?: JSONArray(); WeeklyPlan(o.optInt("weekday"), o.optString("driver"), (0 until pa.length()).mapNotNull { j -> pa.optString(j).takeIf{it.isNotBlank()} }) }
} catch (_: Exception) { emptyList() }
fun saveWeeklyPlans(p: android.content.SharedPreferences, list: List<WeeklyPlan>) {
    val a=JSONArray(); list.forEach { a.put(JSONObject().put("weekday",it.weekday).put("driver",it.driver).put("passengers",JSONArray(it.passengers))) }
    p.edit().putString("weekly_plans",a.toString()).apply()
}
fun persianWeekdayIndex(jalaliDate: String): Int {
    val epoch=jalaliDateEpoch(jalaliDate)
    if(epoch==0L) return -1
    val day=Calendar.getInstance().apply { timeInMillis=epoch }.get(Calendar.DAY_OF_WEEK)
    return if(day==Calendar.SATURDAY) 0 else day // Saturday=0, Sunday=1 ... Friday=6
}
fun isValidJalaliDate(value: String): Boolean {
    return try {
        val digits=value.trim().map { when(it) { in '۰'..'۹' -> '0'+(it-'۰'); in '٠'..'٩' -> '0'+(it-'٠'); else -> it } }.joinToString("")
        val p=digits.split('/', '-', '.')
        if(p.size!=3) return false
        val y=p[0].toInt(); val m=p[1].toInt(); val d=p[2].toInt()
        if(y !in 1300..1500 || m !in 1..12 || d !in 1..31) return false
        val converted = jalaliToGregorian(y, m, d)
        val roundTrip = gregorianToJalali(converted.first, converted.second, converted.third)
        roundTrip.first == y && roundTrip.second == m && roundTrip.third == d
    } catch (_: Exception) { false }
}
data class ReturnAssignment(val date: String, val driver: String, val passenger: String)
data class ReminderItem(val id: Long, val date: String, val time: String, val title: String, val person: String, val destination: String, val repeat: String, val done: Boolean)

fun loadDayPlans(p: android.content.SharedPreferences): List<DayPlan> = try {
    val a = JSONArray(p.getString("day_plans", "[]")); (0 until a.length()).mapNotNull { val o=a.optJSONObject(it) ?: return@mapNotNull null; val pa=o.optJSONArray("passengers") ?: JSONArray(); DayPlan(normalizeJalaliDate(o.optString("date")),o.optString("driver"), (0 until pa.length()).mapNotNull { i -> pa.optString(i).takeIf{it.isNotBlank()} }) }
} catch (_: Exception) { emptyList() }
fun saveDayPlans(p: android.content.SharedPreferences, list: List<DayPlan>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("date",it.date).put("driver",it.driver).put("passengers",JSONArray(it.passengers))) }; p.edit().putString("day_plans",a.toString()).apply() }
fun loadReturnAssignments(p: android.content.SharedPreferences): List<ReturnAssignment> = try { val a=JSONArray(p.getString("return_assignments","[]")); (0 until a.length()).map { val o=a.getJSONObject(it); ReturnAssignment(normalizeJalaliDate(o.optString("date")),o.optString("driver"),o.optString("passenger")) } } catch (_:Exception) { emptyList() }
fun saveReturnAssignments(p: android.content.SharedPreferences, list: List<ReturnAssignment>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("date",it.date).put("driver",it.driver).put("passenger",it.passenger)) }; p.edit().putString("return_assignments",a.toString()).apply() }
fun loadReminders(p: android.content.SharedPreferences): List<ReminderItem> = try { val a=JSONArray(p.getString("reminders","[]")); (0 until a.length()).map { val o=a.getJSONObject(it); ReminderItem(o.optLong("id"),normalizeJalaliDate(o.optString("date")),o.optString("time"),o.optString("title"),o.optString("person"),o.optString("destination"),o.optString("repeat"),o.optBoolean("done")) } } catch (_:Exception) { emptyList() }
fun saveReminders(p: android.content.SharedPreferences, list: List<ReminderItem>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("id",it.id).put("date",it.date).put("time",it.time).put("title",it.title).put("person",it.person).put("destination",it.destination).put("repeat",it.repeat).put("done",it.done)) }; p.edit().putString("reminders",a.toString()).apply() }

@Composable
fun MorningLayoutScreen(date: String, drivers: List<Person>, passengers: List<Person>, plans: List<DayPlan>, weeklyPlans: List<WeeklyPlan>, onSave: (List<DayPlan>) -> Unit, onSaveWeekly: (List<WeeklyPlan>) -> Unit) {
    var chosenDate by remember(date) { mutableStateOf(date) }
    var driver by remember(chosenDate) { mutableStateOf("") }
    var passengerCandidate by remember(chosenDate) { mutableStateOf("") }
    var manualPassengerName by remember(chosenDate) { mutableStateOf("") }
    var passengerNames by remember(chosenDate) { mutableStateOf(emptyList<String>()) }
    var weeklyDay by remember(date) { mutableIntStateOf(0) }
    var weeklyDriver by remember(weeklyDay) { mutableStateOf("") }
    var weeklyPassengerCandidate by remember(weeklyDay) { mutableStateOf("") }
    var weeklyPassengerNames by remember(weeklyDay) { mutableStateOf(emptyList<String>()) }
    val weekdayNames = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه")
    val normalizedDate = normalizeJalaliDate(chosenDate)
    val isRegularWeekday = persianWeekdayIndex(normalizedDate) in 0..4
    val todayPlans = plans.filter { it.date == normalizedDate }.ifEmpty {
        val idx=persianWeekdayIndex(normalizedDate)
        if(idx in 0..4) weeklyPlans.filter{it.weekday==idx}.map{DayPlan(normalizedDate,it.driver,it.passengers)} else emptyList()
    }
    fun addName(current: List<String>, candidate: String): List<String> =
        if(candidate in passengers.map{it.name} && candidate !in current && current.size < 3) current + candidate else current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text("چیدمان رفت", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold)
        OutlinedTextField(chosenDate,{chosenDate=it},label={Text("تاریخ شمسی (سال/ماه/روز)")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Text("برنامه هفتگی ثابت شنبه تا چهارشنبه",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            weekdayNames.forEachIndexed { index, label -> FilterChip(selected=weeklyDay==index,onClick={weeklyDay=index},label={Text(label)}) }
        }
        PersonPicker("راننده برنامه هفتگی",drivers,weeklyDriver,{weeklyDriver=it})
        PersonPicker("جست‌وجوی مسافر برای برنامه هفتگی",passengers,weeklyPassengerCandidate,{weeklyPassengerCandidate=it})
        OutlinedButton(onClick={weeklyPassengerNames=addName(weeklyPassengerNames,weeklyPassengerCandidate);weeklyPassengerCandidate=""},enabled=weeklyPassengerCandidate in passengers.map{it.name} && weeklyPassengerCandidate !in weeklyPassengerNames && weeklyPassengerNames.size<3,modifier=Modifier.fillMaxWidth()) { Text("افزودن مسافر انتخاب‌شده") }
        if(weeklyPassengerNames.isNotEmpty()) {
            Text("مسافران انتخاب‌شده (${weeklyPassengerNames.size}/۳)",style=MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                weeklyPassengerNames.forEach { n -> FilterChip(selected=true,onClick={weeklyPassengerNames=weeklyPassengerNames-n},label={Text(n)},trailingIcon={Icon(Icons.Default.Close,contentDescription="حذف $n")}) }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.fillMaxWidth()) {
            Button(onClick={
                if(weeklyDriver in drivers.map{it.name} && weeklyPassengerNames.isNotEmpty()) {
                    val clean=weeklyPlans.filterNot{it.weekday==weeklyDay && (it.driver==weeklyDriver || it.passengers.any{n->n in weeklyPassengerNames})}
                    onSaveWeekly(clean+WeeklyPlan(weeklyDay,weeklyDriver.trim(),weeklyPassengerNames))
                    weeklyDriver="";weeklyPassengerNames=emptyList();weeklyPassengerCandidate=""
                }
            },enabled=weeklyDriver in drivers.map{it.name}&&weeklyPassengerNames.isNotEmpty(),modifier=Modifier.weight(1f)) { Text("ذخیره الگوی هفتگی") }
            OutlinedButton(onClick={val idx=persianWeekdayIndex(normalizedDate);if(idx in 0..4){val templates=weeklyPlans.filter{it.weekday==idx};if(templates.isNotEmpty())onSave(plans.filterNot{it.date==normalizedDate}+templates.map{DayPlan(normalizedDate,it.driver,it.passengers)})}},enabled=isValidJalaliDate(chosenDate)&&persianWeekdayIndex(normalizedDate) in 0..4,modifier=Modifier.weight(1f)) { Text("اعمال الگو") }
        }
        val selectedTemplates=weeklyPlans.filter{it.weekday==weeklyDay}
        if(selectedTemplates.isNotEmpty()) selectedTemplates.forEach { t ->
            Card(Modifier.fillMaxWidth()) { ListItem(headlineContent={DriverNameWithCall(t.driver,drivers)},supportingContent={Text(t.passengers.joinToString("، "))},trailingContent={Row{TextButton(onClick={weeklyDriver=t.driver;weeklyPassengerNames=t.passengers}){Text("ویرایش")};TextButton(onClick={onSaveWeekly(weeklyPlans-t)}){Text("حذف")}}}) }
        }
        HorizontalDivider()
        Text("چیدمان دستی روز انتخاب‌شده",fontWeight=FontWeight.Bold)
        Text("پنجشنبه و جمعه مستقل از الگوی هفتگی هستند. برای هر راننده حداکثر سه مسافر انتخاب کن.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        PersonPicker("جست‌وجوی راننده",drivers,driver,{driver=it})
        PersonPicker("جست‌وجوی مسافر",passengers,passengerCandidate,{passengerCandidate=it})
        OutlinedButton(onClick={passengerNames=addName(passengerNames,passengerCandidate);passengerCandidate=""},enabled=passengerCandidate in passengers.map{it.name}&&passengerCandidate !in passengerNames&&passengerNames.size<3,modifier=Modifier.fillMaxWidth()){Text("افزودن مسافر انتخاب‌شده")}
        if(!isRegularWeekday) {
            OutlinedTextField(manualPassengerName,{manualPassengerName=it},label={Text("نام آزاد برای پنجشنبه/جمعه")},modifier=Modifier.fillMaxWidth(),singleLine=true)
            OutlinedButton(onClick={val n=manualPassengerName.trim();if(n.isNotBlank()&&n !in passengerNames&&passengerNames.size<3)passengerNames=passengerNames+n;manualPassengerName=""},enabled=manualPassengerName.isNotBlank()&&manualPassengerName.trim() !in passengerNames&&passengerNames.size<3,modifier=Modifier.fillMaxWidth()){Text("افزودن نام دستی")}
        }
        if(passengerNames.isNotEmpty()) {
            Text("مسافران انتخاب‌شده (${passengerNames.size}/۳)",style=MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                passengerNames.forEach { n -> FilterChip(selected=true,onClick={passengerNames=passengerNames-n},label={Text(n)},trailingIcon={Icon(Icons.Default.Close,contentDescription="حذف $n")}) }
            }
        }
        Text("پیشنهاد خودکار بر اساس تطابق آدرس و ظرفیت سه‌نفره انجام می‌شود؛ تصمیم نهایی و اصلاح دستی با مدیر است.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick={
            if(driver in drivers.map{it.name} && passengerNames.isNotEmpty() && isValidJalaliDate(chosenDate) && (!isRegularWeekday || passengerNames.all{n->passengers.any{it.name==n}})) {
                val clean=plans.filterNot{it.date==normalizedDate && (it.driver==driver || it.passengers.any{n->n in passengerNames})}
                onSave(clean+DayPlan(normalizedDate,driver.trim(),passengerNames)); driver="";passengerNames=emptyList();passengerCandidate=""
            }
        },enabled=driver in drivers.map{it.name}&&passengerNames.isNotEmpty()&&isValidJalaliDate(chosenDate),modifier=Modifier.fillMaxWidth().padding(vertical=4.dp)) { Text("ذخیره چیدمان این روز") }
        OutlinedButton(onClick={
            val suggestions=suggestMorningPlans(normalizedDate,drivers,passengers)
            if(suggestions.isNotEmpty() && suggestions.sumOf{it.passengers.size}==passengers.map{it.name}.distinct().size) onSave(plans.filterNot{it.date==normalizedDate}+suggestions)
        },enabled=drivers.isNotEmpty()&&passengers.isNotEmpty()&&passengers.size<=drivers.size*3&&isValidJalaliDate(chosenDate),modifier=Modifier.fillMaxWidth()) { Text("پیشنهاد چینش خودکار") }
        Text("چینش ذخیره‌شده",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=8.dp))
        if(todayPlans.isEmpty()) Text("برای این تاریخ هنوز چیدمانی ثبت نشده است.",style=MaterialTheme.typography.bodySmall)
        todayPlans.forEach { p -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) {
            DriverNameWithCall(p.driver,drivers)
            Text("${p.passengers.size} مسافر • ${p.passengers.joinToString("، ")}")
            Row { TextButton(onClick={driver=p.driver;passengerNames=p.passengers}){Text("ویرایش")};TextButton(onClick={onSave(plans-p)}){Text("حذف")}}
        } } }
    }
}

fun suggestMorningPlans(date:String, drivers:List<Person>, passengers:List<Person>):List<DayPlan> {
    val availableDrivers=drivers.distinctBy{it.name}.filter{it.name.isNotBlank()}
    val unassigned=passengers.distinctBy{it.name}.filter{it.name.isNotBlank()}.toMutableList()
    val orderedDrivers=availableDrivers.sortedByDescending { d ->
        val key=d.address.trim().lowercase(Locale.ROOT)
        if(key.isBlank()) 0 else unassigned.count { it.address.trim().lowercase(Locale.ROOT)==key }
    }
    val result=mutableListOf<DayPlan>()
    orderedDrivers.forEach { driver ->
        val key=driver.address.trim().lowercase(Locale.ROOT)
        val sameAddress=if(key.isBlank()) emptyList() else unassigned.filter{it.address.trim().lowercase(Locale.ROOT)==key}.take(3)
        val chosen=(sameAddress+unassigned.filterNot{it in sameAddress}.take((3-sameAddress.size).coerceAtLeast(0))).take(3)
        if(chosen.isNotEmpty()) {
            result += DayPlan(date,driver.name,chosen.map{it.name})
            unassigned.removeAll(chosen.toSet())
        }
    }
    return result
}

@Composable
fun ReturnLayoutScreen(date: String, plans: List<DayPlan>, weeklyPlans: List<WeeklyPlan>, assignments: List<ReturnAssignment>, drivers: List<Person>, onSave: (List<ReturnAssignment>) -> Unit) {
    var chosenDate by remember(date) { mutableStateOf(date) }
    val normalizedDate=normalizeJalaliDate(chosenDate)
    val morning=plans.filter{it.date==normalizedDate}.ifEmpty{val idx=persianWeekdayIndex(normalizedDate);if(idx in 0..4)weeklyPlans.filter{it.weekday==idx}.map{DayPlan(normalizedDate,it.driver,it.passengers)}else emptyList()};val todayReturns=assignments.filter{it.date==normalizedDate}
    val assigned=todayReturns.map{it.passenger}.toSet();val remaining=morning.flatMap{it.passengers}.distinct().filterNot{it in assigned}
    var driver by remember(chosenDate){mutableStateOf("")};var selected by remember(chosenDate){mutableStateOf(setOf<String>())};var editingPassenger by remember(chosenDate){mutableStateOf("")}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("چیدمان برگشت",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        OutlinedTextField(chosenDate,{chosenDate=it},label={Text("تاریخ شمسی")},modifier=Modifier.fillMaxWidth())
        Text("چیدمان رفت مرجع این روز است؛ تخصیص برگشت آن را تغییر نمی‌دهد.",style=MaterialTheme.typography.bodySmall)
        Text("چیدمان رفت",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=8.dp))
        if(morning.isEmpty())Text("برای این تاریخ چیدمان رفت ثبت نشده است.")
        morning.forEach{p->ListItem(headlineContent={DriverNameWithCall(p.driver,drivers)},supportingContent={Text(p.passengers.joinToString("، "))})}
        HorizontalDivider()
        Text("مسافران تخصیص‌نیافته: ${remaining.size}",fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=8.dp))
        remaining.forEach{n->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(n,Modifier.padding(10.dp));Checkbox(checked=n in selected,onCheckedChange={selected=if(it)selected+n else selected-n})}}
        PersonPicker("جست‌وجوی راننده برگشت",drivers,driver,{driver=it})
        Button(onClick={if(driver.isNotBlank()&&selected.isNotEmpty()){val base=if(editingPassenger.isNotBlank())assignments.filterNot{it.date==normalizedDate&&it.passenger==editingPassenger}else assignments;onSave(base+selected.map{ReturnAssignment(normalizedDate,driver.trim(),it)});selected=emptySet();driver="";editingPassenger=""}},enabled=driver in drivers.map{it.name}&&selected.isNotEmpty()&&isValidJalaliDate(chosenDate),modifier=Modifier.fillMaxWidth()){Text(if(editingPassenger.isBlank())"ثبت تخصیص برگشت" else "ذخیره تغییر راننده") }
        Text("تخصیص‌های ثبت‌شده",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=10.dp))
        todayReturns.forEach{a->ListItem(headlineContent={Text(a.passenger)},supportingContent={DriverNameWithCall(a.driver,drivers)},trailingContent={Row{TextButton(onClick={driver=a.driver;selected=setOf(a.passenger);editingPassenger=a.passenger}){Text("ویرایش")};TextButton(onClick={onSave(assignments-a);if(editingPassenger==a.passenger){editingPassenger="";selected=emptySet();driver=""}}){Text("لغو")}}})}
    }
}


@Composable
fun RemindersScreen(reminders: List<ReminderItem>, people: List<Person>, onSave: (List<ReminderItem>) -> Unit, context: Context) {
    var date by remember { mutableStateOf(persianToday()) }
    var time by remember { mutableStateOf("15:00") }; var title by remember { mutableStateOf("") }; var person by remember { mutableStateOf("") }; var destination by remember { mutableStateOf("") }; var repeat by remember { mutableStateOf("بدون تکرار") }; var editId by remember { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("یادآوری",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("تاریخ را به‌شکل سال/ماه/روز وارد کن.",style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(date,{date=it},label={Text("تاریخ شمسی")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(time,{time=it},label={Text("ساعت؛ مثل 15:00")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(title,{title=it},label={Text("چه کاری باید انجام شود؟")},modifier=Modifier.fillMaxWidth())
        PersonPicker("نام شخص (اختیاری)",people,person,{person=it})
        OutlinedTextField(destination,{destination=it},label={Text("مقصد / محل (اختیاری)")},modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) { listOf("بدون تکرار","روزانه","ماهانه").forEach { FilterChip(selected=repeat==it,onClick={repeat=it},label={Text(it)}) } }
        Button(onClick={ val id=editId ?: System.currentTimeMillis(); val item=ReminderItem(id,date.trim(),time.trim(),title.trim(),person.trim(),destination.trim(),repeat,false); if(item.title.isNotBlank() && (item.person.isBlank() || people.any{it.name==item.person}) && parseReminderDateTime(item.date, item.time) != null){ cancelReminder(context,id); onSave(if(editId==null) reminders+item else reminders.map{if(it.id==id)item else it}); appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),if(editId==null)"ثبت یادآوری" else "ویرایش یادآوری",item.title,"${item.date} ${item.time}"); scheduleReminder(context,item); editId=null; title="";person="";destination="" } },modifier=Modifier.fillMaxWidth()) { Text(if(editId==null) "ذخیره یادآوری و تنظیم آلارم" else "ذخیره تغییرات") }
        Text("یادآوری‌های ثبت‌شده",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=10.dp))
        reminders.sortedWith(compareBy<ReminderItem>{it.done}.thenBy{it.date}.thenBy{it.time}).forEach { r ->
            Card(Modifier.fillMaxWidth().padding(vertical=3.dp)) { Column(Modifier.padding(10.dp)) {
                Text(r.title,fontWeight=FontWeight.Bold); Text("${r.date} • ${r.time} • ${r.repeat}")
                if(r.person.isNotBlank()) Text("شخص: ${r.person}")
                if(r.destination.isNotBlank()) Text("مقصد: ${r.destination}")
                Row {
                    TextButton(onClick={date=r.date;time=r.time;title=r.title;person=r.person;destination=r.destination;repeat=r.repeat;editId=r.id}){Text("ویرایش")}
                    TextButton(onClick={val updated=r.copy(done=!r.done);onSave(reminders.map{if(it.id==r.id)updated else it});if(updated.done)cancelReminder(context,r.id) else scheduleReminder(context,updated);appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),"تغییر یادآوری",r.title,if(updated.done)"انجام شد" else "فعال شد")}){Text(if(r.done) "بازگرداندن" else "انجام شد")}
                    TextButton(onClick={cancelReminder(context,r.id);onSave(reminders.filterNot{it.id==r.id});appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),"حذف یادآوری",r.title,"حذف شد");if(editId==r.id)editId=null}){Text("حذف")}
                }
            } }
        }
    }
}

fun scheduleReminder(context: Context, reminder: ReminderItem) {
    try {
        val parsed = parseReminderDateTime(reminder.date, reminder.time) ?: return
        var triggerAt = parsed.timeInMillis
        if (triggerAt <= System.currentTimeMillis()) {
            if (reminder.repeat == "بدون تکرار") return
            val next = Calendar.getInstance().apply { timeInMillis = triggerAt }
            val originalDay=next.get(Calendar.DAY_OF_MONTH)
            do {
                if (reminder.repeat == "روزانه") next.add(Calendar.DAY_OF_YEAR, 1)
                else if (reminder.repeat == "ماهانه") {
                    next.add(Calendar.MONTH, 1)
                    next.set(Calendar.DAY_OF_MONTH, minOf(originalDay, next.getActualMaximum(Calendar.DAY_OF_MONTH)))
                } else return
            } while (next.timeInMillis <= System.currentTimeMillis())
            triggerAt = next.timeInMillis
        }
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
            .putExtra("title", reminder.title)
            .putExtra("person", reminder.person)
            .putExtra("destination", reminder.destination)
            .putExtra("repeat", reminder.repeat)
            .putExtra("id", reminder.id)
            .putExtra("hour", parsed.get(Calendar.HOUR_OF_DAY))
            .putExtra("minute", parsed.get(Calendar.MINUTE))
            .putExtra("dayOfMonth", parsed.get(Calendar.DAY_OF_MONTH))
            .putExtra("triggerAt", triggerAt)
        val pi = PendingIntent.getBroadcast(context, reminder.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    } catch (_: Exception) { }
}

fun parseReminderDateTime(date: String, time: String): Calendar? {
    val digits = date.trim().map { when (it) {
        in '۰'..'۹' -> '0' + (it - '۰')
        in '٠'..'٩' -> '0' + (it - '٠')
        else -> it
    } }.joinToString("")
    val parts = digits.split('/', '-', '.')
    val normalizedTime = time.trim().map { when (it) {
        in '۰'..'۹' -> '0' + (it - '۰')
        in '٠'..'٩' -> '0' + (it - '٠')
        else -> it
    } }.joinToString("")
    val hm = normalizedTime.split(':')
    if (parts.size != 3 || hm.size != 2) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    val hour = hm[0].toIntOrNull() ?: return null
    val minute = hm[1].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31 || hour !in 0..23 || minute !in 0..59) return null
    val gregorian = if (y < 1700) {
        if (!isValidJalaliDate(date)) return null
        jalaliToGregorian(y, m, d)
    } else Triple(y, m, d)
    return Calendar.getInstance().apply {
        setLenient(false)
        clear()
        set(gregorian.first, gregorian.second - 1, gregorian.third, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
        if (get(Calendar.YEAR) != gregorian.first || get(Calendar.MONTH) != gregorian.second - 1 || get(Calendar.DAY_OF_MONTH) != gregorian.third) throw IllegalArgumentException("Invalid date")
    }
}

fun cancelReminder(context: Context, id: Long) {
    val pi = PendingIntent.getBroadcast(context, id.toInt(), Intent(context, ReminderAlarmReceiver::class.java),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return
    (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi)
    pi.cancel()
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("rahvar_data_v2", Context.MODE_PRIVATE)
            loadReminders(prefs).filter { !it.done }.forEach { scheduleReminder(context, it) }
            return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = "hammasir_reminders"
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(channel, "یادآوری‌های هم‌مسیر", NotificationManager.IMPORTANCE_HIGH))
        val title = intent.getStringExtra("title") ?: "یادآوری هم‌مسیر"
        val person = intent.getStringExtra("person").orEmpty()
        val destination = intent.getStringExtra("destination").orEmpty()
        val body = listOf(person, destination).filter { it.isNotBlank() }.joinToString(" • ")
        val id = intent.getLongExtra("id", System.currentTimeMillis())
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body.ifBlank { "زمان انجام یادآوری رسیده است." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
        manager.notify(id.toInt(), notification)
        val repeat = intent.getStringExtra("repeat").orEmpty()
        if (repeat == "روزانه" || repeat == "ماهانه") {
            val scheduledAt=intent.getLongExtra("triggerAt",System.currentTimeMillis())
            val originalDay=intent.getIntExtra("dayOfMonth",Calendar.getInstance().get(Calendar.DAY_OF_MONTH))
            val next = Calendar.getInstance().apply {
                timeInMillis=scheduledAt
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                do {
                    if (repeat == "روزانه") add(Calendar.DAY_OF_YEAR, 1) else {
                        add(Calendar.MONTH, 1)
                        set(Calendar.DAY_OF_MONTH, minOf(originalDay,getActualMaximum(Calendar.DAY_OF_MONTH)))
                    }
                } while (timeInMillis <= System.currentTimeMillis())
            }
            val nextIntent = Intent(context, ReminderAlarmReceiver::class.java)
                .putExtra("title", title).putExtra("person", person).putExtra("destination", destination)
                .putExtra("repeat", repeat).putExtra("id", id)
                .putExtra("hour", next.get(Calendar.HOUR_OF_DAY)).putExtra("minute", next.get(Calendar.MINUTE))
                .putExtra("dayOfMonth", originalDay).putExtra("triggerAt", next.timeInMillis)
            val pi = PendingIntent.getBroadcast(context, id.toInt(), nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.timeInMillis, pi)
        }
    }
}

// Jalaali to Gregorian conversion (integer arithmetic).
fun jalaliToGregorian(jy:Int,jm:Int,jd:Int):Triple<Int,Int,Int> {
    val g_days_in_month=intArrayOf(31,28,31,30,31,30,31,31,30,31,30,31)
    val j_days_in_month=intArrayOf(31,31,31,31,31,31,30,30,30,30,30,29)
    var jy2=jy+1595; var days=-355668+365*jy2+(jy2/33)*8+((jy2%33+3)/4)+jd
    for(i in 0 until jm-1) days+=j_days_in_month[i]
    var gy=400*(days/146097); days%=146097
    if(days>36524){gy+=100*((--days)/36524);days%=36524;if(days>=365)days++}
    gy+=4*(days/1461);days%=1461
    if(days>365){gy+=(days-1)/365;days=(days-1)%365}
    var gd=days+1; var gm=0
    while(gm<11 && gd>g_days_in_month[gm]+if(gm==1 && ((gy%4==0 && gy%100!=0)||gy%400==0)) 1 else 0){gd-=g_days_in_month[gm]+if(gm==1 && ((gy%4==0 && gy%100!=0)||gy%400==0)) 1 else 0;gm++}
    return Triple(gy,gm+1,gd)
}

// Gregorian to Jalali conversion, using the same calendar arithmetic as jalaliToGregorian.
fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
    val target = java.time.LocalDate.of(gy, gm, gd).toEpochDay()
    var jy = gy - 621
    while (java.time.LocalDate.of(
            jalaliToGregorian(jy, 1, 1).first,
            jalaliToGregorian(jy, 1, 1).second,
            jalaliToGregorian(jy, 1, 1).third
        ).toEpochDay() > target) jy--
    while (true) {
        val nextYear = jalaliToGregorian(jy + 1, 1, 1)
        val nextStart = java.time.LocalDate.of(nextYear.first, nextYear.second, nextYear.third).toEpochDay()
        if (nextStart > target) break
        jy++
    }
    var jm = 1
    while (jm < 12) {
        val nextMonth = jalaliToGregorian(jy, jm + 1, 1)
        val nextStart = java.time.LocalDate.of(nextMonth.first, nextMonth.second, nextMonth.third).toEpochDay()
        if (nextStart > target) break
        jm++
    }
    val monthStart = jalaliToGregorian(jy, jm, 1)
    val day = (target - java.time.LocalDate.of(monthStart.first, monthStart.second, monthStart.third).toEpochDay()).toInt() + 1
    return Triple(jy, jm, day)
}

data class LunchRecord(val id: Long, val date: String, val route: String, val driver: String, val note: String = "")

fun loadLunchRecords(p: android.content.SharedPreferences): List<LunchRecord> = try {
    val a = JSONArray(p.getString("lunch_records", "[]"))
    (0 until a.length()).map { i -> val o=a.getJSONObject(i); LunchRecord(o.optLong("id"),normalizeJalaliDate(o.optString("date")),o.optString("route"),o.optString("driver"),o.optString("note")) }
} catch (_: Exception) { emptyList() }
fun saveLunchRecords(p: android.content.SharedPreferences, list: List<LunchRecord>) {
    val a=JSONArray(); list.forEach { a.put(JSONObject().put("id",it.id).put("date",it.date).put("route",it.route).put("driver",it.driver).put("note",it.note)) }
    p.edit().putString("lunch_records",a.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunchScreen(date: String, drivers: List<Person>, records: List<LunchRecord>, entries: List<Entry>, onSave: (List<LunchRecord>) -> Unit) {
    val context=LocalContext.current
    val routes=listOf("ناهار اداری","ناهار مشیز","ناهار بردسیر")
    var selectedRoute by remember{mutableStateOf(routes.first())};var selectedDriver by remember{mutableStateOf("")};var note by remember{mutableStateOf("")};var range by remember{mutableStateOf("هفته")};var editingRecordId by remember{mutableStateOf<Long?>(null)}
    val todayRecords=records.filter{it.date==date};val sentToday=todayRecords.filter{it.id!=editingRecordId}.map{it.driver}.toSet()
    val month=date.take(7);val monthRecords=records.filter{it.date.startsWith(month)}
    val todayWeekday=weekdayOfJalali(date)
    val now=System.currentTimeMillis()
    val unavailable=drivers.mapNotNull { d -> currentEntry(entries,d.name,date)?.takeIf { it.createdAt>0L && now < it.createdAt + it.durationMinutes*60000L }?.let { d.name } }.toSet()
    val previousSameWeekday=jalaliDateEpoch(date)-7L*86400000L
    val recommended=drivers.filter{it.name !in sentToday && it.name !in unavailable}.sortedWith(
        compareBy<Person>{p->records.count{it.driver==p.name&&it.route==selectedRoute&&jalaliDateEpoch(it.date)==previousSameWeekday}}
            .thenBy{p->monthRecords.count{it.driver==p.name&&it.route==selectedRoute}}
            .thenBy{p->records.count{it.driver==p.name&&it.route==selectedRoute}})
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("برنامه ناهار",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("تاریخ شمسی: $date",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){routes.forEach{r->FilterChip(selected=selectedRoute==r,onClick={selectedRoute=r;selectedDriver=""},label={Text(r)})}}
        Text("پیشنهاد چرخشی برای $selectedRoute",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=8.dp))
        if(unavailable.isNotEmpty()) Text("افراد درگیر مأموریت/وضعیت فعال از پیشنهاد کنار گذاشته شدند.",style=MaterialTheme.typography.bodySmall)
        if(recommended.isNotEmpty())Text("پیشنهاد اول: ${recommended.first().name} • مجموع اعزام‌های ثبت‌شده: ${records.count{it.driver==recommended.first().name&&it.route==selectedRoute}}",style=MaterialTheme.typography.bodySmall)
        PersonPicker("جست‌وجو یا انتخاب راننده",drivers,selectedDriver,{selectedDriver=it})
        OutlinedTextField(note,{note=it},label={Text("توضیحات (اختیاری)")},modifier=Modifier.fillMaxWidth())
        Button(onClick={
            if(drivers.any{it.name==selectedDriver}&&selectedDriver !in sentToday){
                val updatedRecord=LunchRecord(editingRecordId ?: System.currentTimeMillis(),date,selectedRoute,selectedDriver,note.trim())
                val updated=if(editingRecordId==null) records+updatedRecord else records.map{if(it.id==editingRecordId)updatedRecord else it}
                onSave(updated);appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),if(editingRecordId==null)"ثبت ناهار" else "ویرایش ناهار",selectedDriver,"$selectedRoute • $date")
                selectedDriver="";note="";editingRecordId=null
            }
        },enabled=drivers.any{it.name==selectedDriver}&&selectedDriver !in sentToday,modifier=Modifier.fillMaxWidth().padding(top=5.dp)){Text(if(editingRecordId==null)"ثبت اعزام ناهار" else "ذخیره ویرایش ناهار")}
        Button(onClick={val text=buildString{append("سوابق ناهار • $date\n");routes.forEach{route->append("\n$route\n");records.filter{it.route==route}.sortedByDescending{it.date}.forEach{append("${it.date} • ${it.driver}\n")}}};val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text);appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),"اشتراک سوابق ناهار",date,"متن");context.startActivity(Intent.createChooser(intent,"اشتراک سوابق ناهار"))},modifier=Modifier.fillMaxWidth()){Text("اشتراک سوابق ناهار")}
        Button(onClick={
            val rows=mutableListOf(listOf("تاریخ شمسی","مسیر ناهار","راننده","توضیحات"))
            records.sortedByDescending{it.date}.forEach{rows.add(listOf(it.date,it.route,it.driver,it.note))}
            appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),"خروجی اکسل","سوابق ناهار","درخواست ساخت فایل اکسل");shareExcel(context,"سوابق_ناهار_$date.xlsx","سوابق ناهار",rows)
        },modifier=Modifier.fillMaxWidth()){Text("خروجی اکسل سوابق ناهار")}
        Text("سوابق سه مسیر",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=10.dp))
        routes.forEach{route->val count=records.count{it.route==route};val today=records.count{it.route==route&&it.date==date};Card(Modifier.fillMaxWidth().padding(vertical=3.dp)){Column(Modifier.padding(9.dp)){Text(route,fontWeight=FontWeight.Bold);Text("امروز: $today • کل سوابق: $count");records.filter{it.route==route&&it.date==date}.forEach{Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){DriverNameWithCall(it.driver,drivers);Text(" • ${it.date}")}}}}}
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.padding(vertical=6.dp)){listOf("هفته","ماه").forEach{FilterChip(selected=range==it,onClick={range=it},label={Text("سابقه $it")})}}
        val history=if(range=="ماه") monthRecords else records.filter { jalaliDateEpoch(it.date) in (jalaliDateEpoch(date)-6L*86400000L)..jalaliDateEpoch(date) }
        Text("سوابق ${range}انه (همه مسیرها)",fontWeight=FontWeight.Bold)
        history.sortedByDescending{it.date}.forEach { r -> ListItem(
            headlineContent={DriverNameWithCall(r.driver,drivers)},
            supportingContent={Text("${r.route} • ${r.date}${if(r.note.isNotBlank())" • ${r.note}" else ""}")},
            trailingContent={Row {
                TextButton(onClick={selectedRoute=r.route;selectedDriver=r.driver;note=r.note;editingRecordId=r.id}){Text("ویرایش")}
                TextButton(onClick={onSave(records-r);if(editingRecordId==r.id){editingRecordId=null;selectedDriver="";note=""};appendAudit(context.getSharedPreferences("rahvar_data_v2",Context.MODE_PRIVATE),"حذف سابقه ناهار",r.driver,"${r.route} • ${r.date}")}){Text("حذف")}
            }}
        ) }
    }
}

fun jalaliDateEpoch(value:String):Long {
    return try {
        val normalized=normalizeJalaliDate(value)
        if(!isValidJalaliDate(normalized)) return 0L
        val p=normalized.split('/')
        val g=jalaliToGregorian(p[0].toInt(),p[1].toInt(),p[2].toInt())
        java.util.Calendar.getInstance().apply{clear();set(g.first,g.second-1,g.third,12,0,0)}.timeInMillis
    } catch (_:Exception) { 0L }
}

fun weekdayOfJalali(value:String):Int {
    return try {
        val epoch=jalaliDateEpoch(value)
        if(epoch==0L) -1 else java.util.Calendar.getInstance().apply{timeInMillis=epoch}.get(java.util.Calendar.DAY_OF_WEEK)
    } catch (_:Exception) { -1 }
}

@Composable
fun DriverNameWithCall(name:String, drivers:List<Person>) {
    val context=LocalContext.current;val phone=drivers.firstOrNull{it.name==name}?.phone.orEmpty()
    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Text(name,fontWeight=FontWeight.SemiBold);if(phone.isNotBlank()) IconButton(onClick={context.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:${Uri.encode(phone)}")))},modifier=Modifier.size(34.dp)){Icon(Icons.Filled.Call,contentDescription="تماس با $name")} }
}
