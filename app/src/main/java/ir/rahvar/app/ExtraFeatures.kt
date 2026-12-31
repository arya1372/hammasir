package ir.rahvar.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DayPlan(val date: String, val driver: String, val passengers: List<String>)
data class ReturnAssignment(val date: String, val driver: String, val passenger: String)
data class ReminderItem(val id: Long, val date: String, val time: String, val title: String, val person: String, val destination: String, val repeat: String, val done: Boolean)

fun loadDayPlans(p: android.content.SharedPreferences): List<DayPlan> = try {
    val a = JSONArray(p.getString("day_plans", "[]")); (0 until a.length()).map { val o=a.getJSONObject(it); DayPlan(o.optString("date"),o.optString("driver"), (0 until o.optJSONArray("passengers").length()).map { i -> o.getJSONArray("passengers").getString(i) }) }
} catch (_: Exception) { emptyList() }
fun saveDayPlans(p: android.content.SharedPreferences, list: List<DayPlan>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("date",it.date).put("driver",it.driver).put("passengers",JSONArray(it.passengers))) }; p.edit().putString("day_plans",a.toString()).apply() }
fun loadReturnAssignments(p: android.content.SharedPreferences): List<ReturnAssignment> = try { val a=JSONArray(p.getString("return_assignments","[]")); (0 until a.length()).map { val o=a.getJSONObject(it); ReturnAssignment(o.optString("date"),o.optString("driver"),o.optString("passenger")) } } catch (_:Exception) { emptyList() }
fun saveReturnAssignments(p: android.content.SharedPreferences, list: List<ReturnAssignment>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("date",it.date).put("driver",it.driver).put("passenger",it.passenger)) }; p.edit().putString("return_assignments",a.toString()).apply() }
fun loadReminders(p: android.content.SharedPreferences): List<ReminderItem> = try { val a=JSONArray(p.getString("reminders","[]")); (0 until a.length()).map { val o=a.getJSONObject(it); ReminderItem(o.optLong("id"),o.optString("date"),o.optString("time"),o.optString("title"),o.optString("person"),o.optString("destination"),o.optString("repeat"),o.optBoolean("done")) } } catch (_:Exception) { emptyList() }
fun saveReminders(p: android.content.SharedPreferences, list: List<ReminderItem>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("id",it.id).put("date",it.date).put("time",it.time).put("title",it.title).put("person",it.person).put("destination",it.destination).put("repeat",it.repeat).put("done",it.done)) }; p.edit().putString("reminders",a.toString()).apply() }

@Composable
fun MorningLayoutScreen(date: String, drivers: List<Person>, passengers: List<Person>, plans: List<DayPlan>, onSave: (List<DayPlan>) -> Unit) {
    var driver by remember(date) { mutableStateOf("") }; var passengerText by remember(date) { mutableStateOf("") }
    val todayPlans = plans.filter { it.date == date }
    Column(Modifier.fillMaxSize()) {
        Text("چیدمان رفت", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold)
        Text("تاریخ: $date", style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(driver,{driver=it},label={Text("نام راننده")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(passengerText,{passengerText=it},label={Text("نام مسافرها؛ با ویرگول جدا کن")},modifier=Modifier.fillMaxWidth())
        Text("راننده‌های ثبت‌شده: ${drivers.joinToString("، "){it.name}}",style=MaterialTheme.typography.bodySmall)
        Text("مسافرهای ثبت‌شده: ${passengers.joinToString("، "){it.name}}",style=MaterialTheme.typography.bodySmall)
        Button(onClick={ val names=passengerText.split(',', '،').map{it.trim()}.filter{it.isNotBlank()}; if(driver.isNotBlank() && names.isNotEmpty()) { onSave(plans.filterNot{it.date==date && it.driver==driver.trim()} + DayPlan(date,driver.trim(),names)); driver="";passengerText="" } },modifier=Modifier.fillMaxWidth().padding(vertical=8.dp)) { Text("ثبت چیدمان رفت") }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)) { items(todayPlans) { p -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) { Text(p.driver,fontWeight=FontWeight.Bold); Text(p.passengers.joinToString("، ")); TextButton(onClick={onSave(plans-p)}) { Text("حذف چیدمان") } } } } }
    }
}

@Composable
fun ReturnLayoutScreen(date: String, plans: List<DayPlan>, assignments: List<ReturnAssignment>, onSave: (List<ReturnAssignment>) -> Unit) {
    val morning = plans.filter { it.date == date }
    val todayReturns = assignments.filter { it.date == date }
    val assigned = todayReturns.map { it.passenger }.toSet()
    val remaining = morning.flatMap { it.passengers }.distinct().filterNot { it in assigned }
    var driver by remember(date) { mutableStateOf("") }; var selected by remember(date) { mutableStateOf(setOf<String>()) }
    Column(Modifier.fillMaxSize()) {
        Text("چیدمان برگشت",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("فقط برای $date؛ چیدمان صبح تغییر نمی‌کند.",style=MaterialTheme.typography.bodySmall)
        Text("چیدمان رفت امروز",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=8.dp))
        if(morning.isEmpty()) Text("برای این روز هنوز چیدمان رفت ثبت نشده است.")
        morning.forEach { p -> ListItem(headlineContent={Text(p.driver)},supportingContent={Text(p.passengers.joinToString("، "))}) }
        Divider()
        Text("مسافرهای باقی‌مانده برای برگشت: ${remaining.size}",fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=8.dp))
        if(remaining.isEmpty()) Text("همه مسافرها تعیین‌تکلیف شده‌اند.")
        remaining.forEach { name -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(name,modifier=Modifier.padding(10.dp)); Checkbox(checked=name in selected,onCheckedChange={checked->selected=if(checked) selected+name else selected-name}) } }
        OutlinedTextField(driver,{driver=it},label={Text("راننده برگشت")},modifier=Modifier.fillMaxWidth())
        Button(onClick={if(driver.isNotBlank() && selected.isNotEmpty()){onSave(assignments+selected.map{ReturnAssignment(date,driver.trim(),it)});selected=emptySet();driver=""}},modifier=Modifier.fillMaxWidth()) { Text("ثبت مسافرهای انتخاب‌شده برای این راننده") }
        Text("ثبت‌شده‌های برگشت",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=10.dp))
        todayReturns.forEach { a -> ListItem(headlineContent={Text(a.passenger)},supportingContent={Text("راننده: ${a.driver}")},trailingContent={TextButton(onClick={onSave(assignments-a)}){Text("لغو")}}) }
    }
}

@Composable
fun RemindersScreen(reminders: List<ReminderItem>, onSave: (List<ReminderItem>) -> Unit, context: Context) {
    var date by remember { mutableStateOf(SimpleDateFormat("yyyy/MM/dd", Locale("fa","IR")).format(Date())) }
    var time by remember { mutableStateOf("15:00") }; var title by remember { mutableStateOf("") }; var person by remember { mutableStateOf("") }; var destination by remember { mutableStateOf("") }; var repeat by remember { mutableStateOf("بدون تکرار") }; var editId by remember { mutableStateOf<Long?>(null) }
    Column(Modifier.fillMaxSize()) {
        Text("یادآوری",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("تاریخ را به‌شکل سال/ماه/روز وارد کن.",style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(date,{date=it},label={Text("تاریخ شمسی")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(time,{time=it},label={Text("ساعت؛ مثل 15:00")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(title,{title=it},label={Text("چه کاری باید انجام شود؟")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(person,{person=it},label={Text("نام شخص (اختیاری)")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(destination,{destination=it},label={Text("مقصد / محل (اختیاری)")},modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) { listOf("بدون تکرار","روزانه","ماهانه").forEach { FilterChip(selected=repeat==it,onClick={repeat=it},label={Text(it)}) } }
        Button(onClick={ val id=editId ?: System.currentTimeMillis(); val item=ReminderItem(id,date.trim(),time.trim(),title.trim(),person.trim(),destination.trim(),repeat,false); if(item.title.isNotBlank() && item.date.isNotBlank() && item.time.matches(Regex("\\d{1,2}:\\d{2}"))){ cancelReminder(context,id); onSave(if(editId==null) reminders+item else reminders.map{if(it.id==id)item else it}); scheduleReminder(context,item); editId=null; title="";person="";destination="" } },modifier=Modifier.fillMaxWidth()) { Text(if(editId==null) "ذخیره یادآوری و تنظیم آلارم" else "ذخیره تغییرات") }
        Text("یادآوری‌های ثبت‌شده",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=10.dp))
        LazyColumn(verticalArrangement=Arrangement.spacedBy(5.dp)) { items(reminders.sortedWith(compareBy<ReminderItem>{it.done}.thenBy{it.date}.thenBy{it.time})) { r -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) { Text(r.title,fontWeight=FontWeight.Bold); Text("${r.date} • ${r.time} • ${r.repeat}"); if(r.person.isNotBlank()) Text("شخص: ${r.person}"); if(r.destination.isNotBlank()) Text("مقصد: ${r.destination}"); Row { TextButton(onClick={date=r.date;time=r.time;title=r.title;person=r.person;destination=r.destination;repeat=r.repeat;editId=r.id}){Text("ویرایش")}; TextButton(onClick={onSave(reminders.map{if(it.id==r.id) it.copy(done=!it.done) else it})}){Text(if(r.done) "بازگرداندن" else "انجام شد")}; TextButton(onClick={cancelReminder(context,r.id);onSave(reminders.filterNot{it.id==r.id});if(editId==r.id)editId=null}){Text("حذف")} } } } } }
    }
}

fun scheduleReminder(context: Context, reminder: ReminderItem) {
    try {
        val digits = reminder.date.map { when(it) { in '۰'..'۹' -> '0'+(it-'۰'); in '٠'..'٩' -> '0'+(it-'٠'); else -> it } }.joinToString("")
        val parts=digits.split('/', '-', '.'); if(parts.size!=3) return
        val y=parts[0].toInt(); val m=parts[1].toInt(); val d=parts[2].toInt(); val hm=reminder.time.split(':'); val hour=hm[0].toInt(); val minute=hm[1].toInt()
        // Accept Gregorian dates directly; Jalali input is converted below.
        val gregorian=if(y<1700) jalaliToGregorian(y,m,d) else Triple(y,m,d)
        val cal=Calendar.getInstance().apply { set(gregorian.first,gregorian.second-1,gregorian.third,hour,minute,0);set(Calendar.MILLISECOND,0) }
        if(cal.timeInMillis<=System.currentTimeMillis()) return
        val intent=Intent(context,ReminderAlarmReceiver::class.java).putExtra("title",reminder.title).putExtra("person",reminder.person).putExtra("destination",reminder.destination).putExtra("repeat",reminder.repeat).putExtra("id",reminder.id)
        val pi=PendingIntent.getBroadcast(context,reminder.id.toInt(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pi)
    } catch (_:Exception) { }
}
fun cancelReminder(context: Context,id:Long) { val pi=PendingIntent.getBroadcast(context,id.toInt(),Intent(context,ReminderAlarmReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) ?: return; (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi);pi.cancel() }

class ReminderAlarmReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs=context.getSharedPreferences("rahvar_data_v2", Context.MODE_PRIVATE)
            loadReminders(prefs).filter { !it.done }.forEach { scheduleReminder(context,it) }
            return
        }
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel="hammasir_reminders"
        if(Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(NotificationChannel(channel,"یادآوری‌های هم‌مسیر",NotificationManager.IMPORTANCE_HIGH))
        val title=intent.getStringExtra("title") ?: "یادآوری هم‌مسیر"; val person=intent.getStringExtra("person").orEmpty(); val destination=intent.getStringExtra("destination").orEmpty()
        val body=listOf(person,destination).filter{it.isNotBlank()}.joinToString(" • ")
        val notification=NotificationCompat.Builder(context,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body.ifBlank{"زمان انجام یادآوری رسیده است."}).setStyle(NotificationCompat.BigTextStyle().bigText(listOf(title,body).filter{it.isNotBlank()}.joinToString("\n"))).setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
        val id=intent.getLongExtra("id",System.currentTimeMillis())
        manager.notify(id.toInt(),notification)
        val repeat=intent.getStringExtra("repeat").orEmpty()
        if (repeat=="روزانه" || repeat=="ماهانه") {
            val next=Calendar.getInstance().apply { if(repeat=="روزانه") add(Calendar.DAY_OF_YEAR,1) else add(Calendar.MONTH,1); set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0) }
            val nextIntent=Intent(context,ReminderAlarmReceiver::class.java).putExtra("title",title).putExtra("person",person).putExtra("destination",destination).putExtra("repeat",repeat).putExtra("id",id)
            val pi=PendingIntent.getBroadcast(context,id.toInt(),nextIntent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.timeInMillis,pi)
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

data class LunchRecord(val id: Long, val date: String, val route: String, val driver: String, val note: String = "")

fun loadLunchRecords(p: android.content.SharedPreferences): List<LunchRecord> = try {
    val a = JSONArray(p.getString("lunch_records", "[]"))
    (0 until a.length()).map { i -> val o=a.getJSONObject(i); LunchRecord(o.optLong("id"),o.optString("date"),o.optString("route"),o.optString("driver"),o.optString("note")) }
} catch (_: Exception) { emptyList() }
fun saveLunchRecords(p: android.content.SharedPreferences, list: List<LunchRecord>) {
    val a=JSONArray(); list.forEach { a.put(JSONObject().put("id",it.id).put("date",it.date).put("route",it.route).put("driver",it.driver).put("note",it.note)) }
    p.edit().putString("lunch_records",a.toString()).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunchScreen(date: String, drivers: List<Person>, records: List<LunchRecord>, onSave: (List<LunchRecord>) -> Unit) {
    val routes = listOf("ناهار اداری", "ناهار مشیز", "ناهار بردسیر")
    var selectedRoute by remember { mutableStateOf(routes.first()) }
    var selectedDriver by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val todays = records.filter { it.date == date && it.route == selectedRoute }
    val sentToday = todays.map { it.driver }.toSet()
    val historicalCounts = records.filter { it.route == selectedRoute }.groupingBy { it.driver }.eachCount()
    Column(Modifier.fillMaxSize()) {
        Text("برنامه ناهار", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold)
        Text("تاریخ: $date • سوابق هر مسیر جداگانه نگهداری می‌شود.", style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            routes.forEach { route -> FilterChip(selected=selectedRoute==route,onClick={selectedRoute=route;selectedDriver=""},label={Text(route)}) }
        }
        Text("ثبت راننده برای $selectedRoute",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=10.dp))
        if (drivers.isEmpty()) Text("ابتدا راننده‌ها را ثبت کن.")
        else {
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=it}) {
                OutlinedTextField(value=selectedDriver,onValueChange={selectedDriver=it},label={Text("جست‌وجو و انتخاب راننده")},modifier=Modifier.menuAnchor().fillMaxWidth(),singleLine=true)
                ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                    drivers.filter { it.name.contains(selectedDriver,ignoreCase=true) || selectedDriver.isBlank() }.forEach { d ->
                        DropdownMenuItem(text={Text(d.name)},onClick={selectedDriver=d.name;expanded=false})
                    }
                }
            }
        }
        OutlinedTextField(note,{note=it},label={Text("توضیحات (اختیاری)")},modifier=Modifier.fillMaxWidth())
        Button(onClick={ if(selectedDriver.isNotBlank() && selectedDriver !in sentToday) { onSave(records+LunchRecord(System.currentTimeMillis(),date,selectedRoute,selectedDriver,note.trim()));selectedDriver="";note="" } },enabled=selectedDriver.isNotBlank() && selectedDriver !in sentToday,modifier=Modifier.fillMaxWidth().padding(top=6.dp)) { Text("ثبت اعزام برای ناهار") }
        Text("وضعیت راننده‌ها در این مسیر",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=14.dp))
        Text("اعزام‌شده امروز: ${sentToday.size} نفر",style=MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            items(drivers) { d ->
                val went=d.name in sentToday
                val total=historicalCounts[d.name] ?: 0
                Card(Modifier.fillMaxWidth()) {
                    ListItem(headlineContent={Text(d.name,fontWeight=FontWeight.SemiBold)},supportingContent={Text(if(went) "امروز رفته • سوابق این مسیر: $total بار" else "امروز نرفته • سوابق این مسیر: $total بار")},trailingContent={
                        Row {
                            Text(if(went) "رفته" else "نرفته",color=if(went) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            if(went) TextButton(onClick={onSave(records.filterNot{it.date==date&&it.route==selectedRoute&&it.driver==d.name})}){Text("لغو")}
                        }
                    })
                }
            }
            item {
                TextButton(onClick={showHistory=!showHistory}) { Text(if(showHistory) "بستن سوابق" else "نمایش سوابق قبلی این مسیر") }
                if(showHistory) records.filter{it.route==selectedRoute}.sortedByDescending{it.date}.forEach { r ->
                    ListItem(headlineContent={Text(r.driver)},supportingContent={Text("${r.date} • ${r.note}")},trailingContent={TextButton(onClick={onSave(records-r)}){Text("حذف")}})
                }
            }
        }
    }
}
