package ir.rahvar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        setContent { RahvarApp() }
    }
}

data class Person(val name:String, val phone:String, val address:String, val note:String="")
data class Entry(val kind:String, val person:String, val vehicle:String, val detail:String, val time:String, val date:String, val km:Double=0.0, val createdAt:Long=0L, val durationMinutes:Int=0)

fun persianToday(): String {
    val today = java.util.Calendar.getInstance()
    val jalali = gregorianToJalali(
        today.get(java.util.Calendar.YEAR),
        today.get(java.util.Calendar.MONTH) + 1,
        today.get(java.util.Calendar.DAY_OF_MONTH)
    )
    return "%04d/%02d/%02d".format(Locale.US, jalali.first, jalali.second, jalali.third)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun RahvarApp() {
    val ctx= LocalContext.current
    val prefs= remember { ctx.getSharedPreferences("rahvar_data_v2", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf("رهسپار") }
    var moreExpanded by remember { mutableStateOf(false) }
    var clockNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while(true) { delay(15_000); clockNow=System.currentTimeMillis() } }
    var drivers by remember { mutableStateOf(loadPeople(prefs,"drivers")) }
    var passengers by remember { mutableStateOf(loadPeople(prefs,"passengers")) }
    var entries by remember { mutableStateOf(loadEntries(prefs)) }
    var dayPlans by remember { mutableStateOf(loadDayPlans(prefs)) }
    var weeklyPlans by remember { mutableStateOf(loadWeeklyPlans(prefs)) }
    var returnAssignments by remember { mutableStateOf(loadReturnAssignments(prefs)) }
    var reminders by remember { mutableStateOf(loadReminders(prefs)) }
    var lunchRecords by remember { mutableStateOf(loadLunchRecords(prefs)) }
    var manualFree by remember { mutableStateOf(loadFreeDrivers(prefs)) }
    var dialog by remember { mutableStateOf("") }
    var editPerson by remember { mutableStateOf<Person?>(null) }
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    val today=persianToday(); val month=today.take(7)
    fun savePeople(key:String,list:List<Person>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("name",it.name).put("phone",it.phone).put("address",it.address).put("note",it.note)) }; prefs.edit().putString(key,a.toString()).apply() }
    fun saveEntries() { val a=JSONArray(); entries.forEach { e->a.put(JSONObject().put("kind",e.kind).put("person",e.person).put("vehicle",e.vehicle).put("detail",e.detail).put("time",e.time).put("date",e.date).put("km",e.km).put("createdAt",e.createdAt).put("durationMinutes",e.durationMinutes)) }; prefs.edit().putString("entries",a.toString()).apply() }
    fun share(text:String, title:String="اشتراک‌گذاری هم‌مسیر") { val i=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text); ctx.startActivity(Intent.createChooser(i,title)) }
    val nav=listOf("رهسپار","چیدمان رفت","چیدمان برگشت","ناهار","بیشتر")
    val moreItems=listOf("ثبت روزانه","گزارش‌ها","سوابق تغییرات","یادآوری","اطلاعات راننده","اطلاعات مسافر")
    MaterialTheme(colorScheme=lightColorScheme(primary=androidx.compose.ui.graphics.Color(0xFF12665B),secondary=androidx.compose.ui.graphics.Color(0xFFDB8B35),surface=androidx.compose.ui.graphics.Color(0xFFF7F8FA))) {
        Scaffold(topBar={ TopAppBar(title={Text("هم‌مسیر",fontWeight=FontWeight.Bold)},actions={Text(today,Modifier.padding(end=12.dp),fontWeight=FontWeight.SemiBold)}) },
            bottomBar={ NavigationBar { nav.forEach { label ->
                val icon=when(label){"رهسپار"->Icons.Default.Dashboard;"چیدمان رفت"->Icons.Default.Route;"چیدمان برگشت"->Icons.Default.SwapHoriz;"ناهار"->Icons.Default.Restaurant;else->Icons.Default.MoreVert }
                NavigationBarItem(selected=if(label=="بیشتر") tab in moreItems else tab==label,onClick={if(label=="بیشتر")moreExpanded=true else tab=label},icon={
                    Box { Icon(icon,contentDescription=label); DropdownMenu(expanded=label=="بیشتر"&&moreExpanded,onDismissRequest={moreExpanded=false}) { moreItems.forEach { item -> DropdownMenuItem(text={Text(item)},onClick={tab=item;moreExpanded=false}) } } }
                },label={Text(label, maxLines=1)})
            } } }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize().padding(horizontal=14.dp, vertical=10.dp)) {
                when(tab) {
                    "رهسپار" -> {
                        Text("رهسپار امروز",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Text("وضعیت و برنامه راننده‌ها • $today",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        val active=drivers.count { d -> manualFree.contains(d.name) || currentEntry(entries,d.name,today)==null || currentEntry(entries,d.name,today)!!.createdAt==0L || clockNow>=currentEntry(entries,d.name,today)!!.createdAt+currentEntry(entries,d.name,today)!!.durationMinutes*60000L }
                        Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) { SmallStat("راننده‌ها",drivers.size.toString(),Modifier.weight(1f));SmallStat("فعال",active.toString(),Modifier.weight(1f));SmallStat("ثبت امروز",entries.count{it.date==today}.toString(),Modifier.weight(1f)) }
                        if(drivers.isEmpty()) Text("ابتدا راننده‌ها را از بخش اطلاعات راننده ثبت کن.")
                        val todayDayPlans=dayPlans.filter{it.date==today}
                        val weekday=persianWeekdayIndex(today)
                        val effectiveTodayPlans=if(todayDayPlans.isNotEmpty())todayDayPlans else if(weekday in 0..4)weeklyPlans.filter{it.weekday==weekday}.map{DayPlan(today,it.driver,it.passengers)} else emptyList()
                        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(drivers) { d ->
                            val latest=currentEntry(entries,d.name,today)
                            val expired=latest!=null && latest.createdAt>0L && clockNow>=latest.createdAt+latest.durationMinutes*60000L
                            val status=if(manualFree.contains(d.name)||expired) "فعال" else latest?.kind ?: "فعال"
                            val color=when(status){"مأموریت"->androidx.compose.ui.graphics.Color(0xFFB45309);"غایب"->androidx.compose.ui.graphics.Color(0xFF64748B);"رفت‌وبرگشت کرمان","رفت‌وبرگشت بردسیر"->androidx.compose.ui.graphics.Color(0xFF2563EB);"داخل سایت"->androidx.compose.ui.graphics.Color(0xFF0F8B65);else->androidx.compose.ui.graphics.Color(0xFF16834A)}
                            Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=color.copy(alpha=.07f))) { Column(Modifier.padding(12.dp)) {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                    Row { Text(d.name,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium); if(d.phone.isNotBlank()) IconButton(onClick={ctx.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:${Uri.encode(d.phone)}")))},modifier=Modifier.size(34.dp)){Icon(Icons.Default.Call,"تماس")} }
                                    AssistChip(onClick={},label={Text((if(status=="داخل سایت")"▣ " else if(status=="مأموریت")"◆ " else if(status=="غایب")"⊘ " else if(status.startsWith("رفت"))"↔ " else "● ")+status)})
                                }
                                val assigned=effectiveTodayPlans.filter{it.driver==d.name}.flatMap{it.passengers}
                                if(assigned.isNotEmpty()) Text("مسافران رفت: ${assigned.joinToString("، ")}")
                                val returnPassengers=returnAssignments.filter{it.date==today&&it.driver==d.name}.map{it.passenger}
                                if(returnPassengers.isNotEmpty()) Text("مسافران برگشت: ${returnPassengers.joinToString("، ")}")
                                if(latest!=null&&!expired) Text("${latest.detail} • بازگشت خودکار پس از ${latest.durationMinutes} دقیقه",style=MaterialTheme.typography.bodySmall)
                                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick={addEntry("داخل سایت",d.name,"",today,entries){entries=it;manualFree=manualFree-d.name;saveFreeDrivers(prefs,manualFree);appendAudit(prefs,"ثبت وضعیت",d.name,"داخل سایت");saveEntries()}}){Text("▣ داخل سایت")}
                                    TextButton(onClick={addEntry("رفت‌وبرگشت کرمان",d.name,"",today,entries){entries=it;manualFree=manualFree-d.name;saveFreeDrivers(prefs,manualFree);appendAudit(prefs,"ثبت وضعیت",d.name,"رفت‌وبرگشت کرمان");saveEntries()}}){Text("↔ کرمان")}
                                    TextButton(onClick={addEntry("رفت‌وبرگشت بردسیر",d.name,"",today,entries){entries=it;manualFree=manualFree-d.name;saveFreeDrivers(prefs,manualFree);appendAudit(prefs,"ثبت وضعیت",d.name,"رفت‌وبرگشت بردسیر");saveEntries()}}){Text("↔ بردسیر")}
                                    TextButton(onClick={tab="ثبت روزانه"}){Text("مأموریت")}
                                    TextButton(onClick={manualFree=manualFree+d.name;saveFreeDrivers(prefs,manualFree);appendAudit(prefs,"تغییر وضعیت",d.name,"فعال/آماده‌به‌کار")}){Text("فعال")}
                                    TextButton(onClick={val updated=entries+Entry("غایب",d.name,"","عدم حضور ثبت‌شده","",today,0.0,System.currentTimeMillis(),1440);entries=updated;manualFree=manualFree-d.name;saveFreeDrivers(prefs,manualFree);saveEntries();appendAudit(prefs,"ثبت عدم حضور",d.name,today)}){Text("غایب امروز")}
                                }
                            } }
                        } }
                    }
                    "چیدمان رفت" -> MorningLayoutScreen(today,drivers,passengers,dayPlans,weeklyPlans,{dayPlans=it;saveDayPlans(prefs,it);appendAudit(prefs,"تغییر چیدمان رفت",today,"تعداد گروه‌ها: ${it.count{p->p.date==today}}")},{weeklyPlans=it;saveWeeklyPlans(prefs,it);appendAudit(prefs,"تغییر برنامه هفتگی","برنامه هفتگی","تعداد گروه‌ها: ${it.size}")})
                    "چیدمان برگشت" -> ReturnLayoutScreen(today,dayPlans,weeklyPlans,returnAssignments,drivers){returnAssignments=it;saveReturnAssignments(prefs,it);appendAudit(prefs,"تغییر چیدمان برگشت",today,"تعداد تخصیص‌ها: ${it.count{a->a.date==today}}")}
                    "ناهار" -> LunchScreen(today,drivers,lunchRecords,entries){lunchRecords=it;saveLunchRecords(prefs,it);appendAudit(prefs,"تغییر سوابق ناهار",today,"تعداد سوابق: ${it.size}")}
                    "یادآوری" -> RemindersScreen(reminders,drivers+passengers,{reminders=it;saveReminders(prefs,it);appendAudit(prefs,"تغییر یادآوری","یادآوری‌ها","تعداد: ${it.size}")},ctx)
                    "سوابق تغییرات" -> AuditScreen(prefs,ctx)
                    "اطلاعات راننده", "اطلاعات مسافر" -> {
                        val isDriver=tab=="اطلاعات راننده"; val list=if(isDriver)drivers else passengers; val key=if(isDriver)"drivers" else "passengers"
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(if(isDriver)"اطلاعات راننده‌ها" else "اطلاعات مسافرها",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Button(onClick={editPerson=null;name="";phone="";address="";note="";dialog=key}){Text("افزودن +")}}
                        LazyColumn { items(list){ person -> var showDetails by remember(person.name) { mutableStateOf(false) }; Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){Column(Modifier.padding(12.dp)){
                            Row { TextButton(onClick={showDetails=!showDetails},modifier=Modifier.weight(1f)){Text(person.name,fontWeight=FontWeight.Bold)}; if(person.phone.isNotBlank()) IconButton(onClick={ctx.startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:${Uri.encode(person.phone)}")))}){Icon(Icons.Default.Call,"تماس")} }
                            if(showDetails) { if(person.phone.isNotBlank())Text("شماره: ${person.phone}");if(person.address.isNotBlank())Text("آدرس: ${person.address}");if(person.note.isNotBlank())Text(person.note) }
                            Row { TextButton(onClick={editPerson=person;name=person.name;phone=person.phone;address=person.address;note=person.note;dialog=key}){Text("ویرایش")};TextButton(onClick={if(isDriver)drivers=drivers-person else passengers=passengers-person;savePeople(key,if(isDriver)drivers else passengers);appendAudit(prefs,"حذف فرد",person.name,if(isDriver)"راننده" else "مسافر")}){Text("حذف")} }
                        }}} }
                    }
                    "ثبت روزانه" -> {
                        var person by remember { mutableStateOf("") }; var detail by remember { mutableStateOf("") }; var kmText by remember { mutableStateOf("") }; var missionDate by remember { mutableStateOf(today) }; var outside by remember { mutableStateOf(false) }
                        var kind by remember { mutableStateOf("مأموریت") }
                        Text("ثبت عملیات",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("مأموریت","داخل سایت","رفت‌وبرگشت کرمان","رفت‌وبرگشت بردسیر").forEach{FilterChip(selected=kind==it,onClick={kind=it},label={Text(it)})}}
                        PersonPicker("راننده",drivers,person,{person=it})
                        if(kind=="مأموریت") { OutlinedTextField(missionDate,{missionDate=it},label={Text("تاریخ شمسی (قابل ویرایش؛ سال/ماه/روز)")},modifier=Modifier.fillMaxWidth());Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(outside,{outside=it});Text("مأموریت خارج استان (۲ روز)")};OutlinedTextField(kmText,{kmText=it},label={Text("کیلومتر طی‌شده")},modifier=Modifier.fillMaxWidth()) }
                        OutlinedTextField(detail,{detail=it},label={Text(if(kind=="مأموریت")"مقصد مأموریت" else "توضیحات (اختیاری)")},modifier=Modifier.fillMaxWidth())
                        Button(onClick={val km=if(kind=="مأموریت")parseLocalizedKm(kmText) else 0.0; if(person in drivers.map{it.name}&&(kind!="مأموریت"||(km!=null&&isValidJalaliDate(missionDate)))){val dur=when(kind){"داخل سایت"->15;"رفت‌وبرگشت کرمان"->120;"رفت‌وبرگشت بردسیر"->45;else->if(outside)2880 else 1440};val date=if(kind=="مأموریت")normalizeJalaliDate(missionDate) else today;val eventNow=if(date==today)System.currentTimeMillis() else 0L;val activeDuration=if(date==today)dur else 0;entries=entries+Entry(kind,person,"",detail.trim(),SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date()),date,km?:0.0,eventNow,activeDuration);if(date==today){manualFree=manualFree-person;saveFreeDrivers(prefs,manualFree)};appendAudit(prefs,"ثبت عملیات",person,"$kind • $date • ${if(kind=="مأموریت")"${km} کیلومتر" else "بدون کیلومتر"}");saveEntries();person="";detail="";kmText=""}},enabled=person in drivers.map{it.name}&&(kind!="مأموریت"||(parseLocalizedKm(kmText)!=null&&isValidJalaliDate(missionDate))),modifier=Modifier.fillMaxWidth().padding(top=8.dp)){Text("ثبت")}
                        Text("ثبت‌های امروز",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp));LazyColumn { items(entries.filter{it.date==today}.reversed()){e->ListItem(headlineContent={Text("${e.kind} • ${e.person}")},supportingContent={Text("${e.detail} • ${if(e.kind=="مأموریت")"${e.km} کیلومتر" else "بدون کیلومتر"}")})} }
                    }
                    "گزارش‌ها" -> {
                        var rankingPeriod by remember { mutableStateOf("ماه جاری") }
                        Text("گزارش و رتبه‌بندی راننده‌ها",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        val monthly=entries.filter{it.date.startsWith(month)}
                        val rankingSource=if(rankingPeriod=="ماه جاری")monthly else entries
                        val ranking=drivers.map{d->d.name to rankingSource.filter{it.kind=="مأموریت"&&it.person==d.name}.sumOf{it.km}}.sortedBy{it.second}
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.padding(top=8.dp)){listOf("ماه جاری","کل سوابق").forEach{FilterChip(selected=rankingPeriod==it,onClick={rankingPeriod=it},label={Text(it)})}}
                        Text("رتبه‌بندی $rankingPeriod بر اساس کیلومتر مأموریت (کم به زیاد)",fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=8.dp))
                        ranking.forEachIndexed{i,p->Column(Modifier.fillMaxWidth().padding(vertical=3.dp)){ListItem(headlineContent={Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("${i+1}. ");DriverNameWithCall(p.first,drivers)}},trailingContent={Text("${p.second} km")});val maxKm=(ranking.maxOfOrNull{it.second}?:0.0).coerceAtLeast(1.0);LinearProgressIndicator(progress=(p.second/maxKm).toFloat().coerceIn(0f,1f),modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp))}}
                        listOf("مأموریت","داخل سایت","رفت‌وبرگشت کرمان","رفت‌وبرگشت بردسیر").forEach{k->val count=monthly.count{it.kind==k};val dailyCount=entries.count{it.kind==k&&it.date==today};ListItem(headlineContent={Text(k)},trailingContent={Text("امروز: $dailyCount • ماه: $count • کل: ${entries.count{it.kind==k}}")})}
                        Button(onClick={
                            val rows=mutableListOf(listOf("نوع عملیات","تاریخ شمسی","راننده","شرح/مقصد","کیلومتر"))
                            entries.filter{it.date==today}.forEach{rows.add(listOf(it.kind,it.date,it.person,it.detail,if(it.kind=="مأموریت")it.km.toString() else ""))}
                            appendAudit(prefs,"خروجی اکسل","گزارش‌ها","درخواست ساخت فایل اکسل");shareExcel(ctx,"گزارش_روزانه_$today.xlsx","گزارش روزانه",rows)
                        },modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.TableView,null);Spacer(Modifier.width(6.dp));Text("خروجی اکسل گزارش روزانه")}
                        Button(onClick={
                            val idx=persianWeekdayIndex(today)
                            val daily=dayPlans.filter{it.date==today}.ifEmpty{if(idx in 0..4)weeklyPlans.filter{it.weekday==idx}.map{DayPlan(today,it.driver,it.passengers)}else emptyList()}
                            appendAudit(prefs,"اشتراک چیدمان رفت",today,"روزانه");share(buildWeeklyText(daily,today),"اشتراک چیدمان رفت")
                        },modifier=Modifier.fillMaxWidth()){Text("اشتراک چیدمان رفت روزانه (متن)")}
                        Button(onClick={appendAudit(prefs,"اشتراک چیدمان رفت","برنامه هفتگی","هفتگی");share(buildWeeklyTemplateText(weeklyPlans))},modifier=Modifier.fillMaxWidth()){Text("اشتراک برنامه هفتگی رفت (متن)")}
                        Button(onClick={appendAudit(prefs,"اشتراک چیدمان برگشت",today,"متن");share(buildReturnText(returnAssignments,today))},modifier=Modifier.fillMaxWidth()){Text("اشتراک چیدمان برگشت (متن)")}
                        Button(onClick={
                            val rows=mutableListOf(listOf("تاریخ شمسی","راننده برگشت","مسافر"))
                            returnAssignments.filter{it.date==today}.forEach{rows.add(listOf(it.date,it.driver,it.passenger))}
                            appendAudit(prefs,"خروجی اکسل","گزارش‌ها","درخواست ساخت فایل اکسل");shareExcel(ctx,"چیدمان_برگشت_$today.xlsx","چیدمان برگشت",rows)
                        },modifier=Modifier.fillMaxWidth()){Text("خروجی اکسل چیدمان برگشت")}
                        listOf("مأموریت","داخل سایت","رفت‌وبرگشت کرمان","رفت‌وبرگشت بردسیر").forEach { category ->
                            Button(onClick={
                                val rows=mutableListOf(listOf("نوع عملیات","تاریخ شمسی","راننده","شرح/مقصد","کیلومتر"))
                                entries.filter{it.kind==category&&it.date==today}.forEach{rows.add(listOf(it.kind,it.date,it.person,it.detail,if(category=="مأموریت")it.km.toString() else ""))}
                                appendAudit(prefs,"خروجی اکسل","گزارش‌ها","درخواست ساخت فایل اکسل");shareExcel(ctx,"${category}_روزانه_$today.xlsx",category,rows)
                            },modifier=Modifier.fillMaxWidth()){Text("خروجی اکسل روزانه $category")}
                            Button(onClick={
                                val rows=mutableListOf(listOf("نوع عملیات","تاریخ شمسی","راننده","شرح/مقصد","کیلومتر"))
                                entries.filter{it.kind==category&&it.date.startsWith(month)}.forEach{rows.add(listOf(it.kind,it.date,it.person,it.detail,if(category=="مأموریت")it.km.toString() else ""))}
                                appendAudit(prefs,"خروجی اکسل","گزارش‌ها","درخواست ساخت فایل اکسل");shareExcel(ctx,"${category}_ماهانه_$month.xlsx",category,rows)
                            },modifier=Modifier.fillMaxWidth()){Text("خروجی اکسل ماهانه $category")}
                            Button(onClick={
                                val rows=mutableListOf(listOf("نوع عملیات","تاریخ شمسی","راننده","شرح/مقصد","کیلومتر"))
                                entries.filter{it.kind==category}.sortedBy{it.date}.forEach{rows.add(listOf(it.kind,it.date,it.person,it.detail,if(category=="مأموریت")it.km.toString() else ""))}
                                appendAudit(prefs,"خروجی اکسل","گزارش‌ها","درخواست ساخت فایل اکسل");shareExcel(ctx,"${category}_کل_سوابق.xlsx",category,rows)
                            },modifier=Modifier.fillMaxWidth()){Text("خروجی اکسل کلی $category")}
                        }
                    }
                }
            }
        }
        if(dialog=="drivers"||dialog=="passengers") AlertDialog(onDismissRequest={dialog=""},title={Text(if(dialog=="drivers")"اطلاعات راننده" else "اطلاعات مسافر")},text={Column{OutlinedTextField(name,{name=it},label={Text("نام و نام خانوادگی")});OutlinedTextField(phone,{phone=it},label={Text("شماره تماس")});OutlinedTextField(address,{address=it},label={Text("آدرس")});OutlinedTextField(note,{note=it},label={Text("توضیحات")})}},confirmButton={TextButton(onClick={val key=dialog;val isDriver=key=="drivers";val list=if(isDriver)drivers else passengers;val person=Person(name.trim(),phone.trim(),address.trim(),note.trim());if(person.name.isNotBlank() && list.none{it.name.equals(person.name,true) && it.name!=editPerson?.name}){val updated=if(editPerson==null)list+person else list.map{if(it.name==editPerson!!.name)person else it};if(isDriver)drivers=updated else passengers=updated;savePeople(key,updated);appendAudit(prefs,if(editPerson==null)"افزودن فرد" else "ویرایش فرد",person.name,if(isDriver)"راننده" else "مسافر")};dialog=""}){Text("ذخیره")}},dismissButton={TextButton(onClick={dialog=""}){Text("انصراف")}})
    }
}

@Composable fun PersonPicker(label:String, people:List<Person>, value:String, onChange:(String)->Unit){var expanded by remember{mutableStateOf(false)};Column{OutlinedTextField(value,onValueChange={onChange(it);expanded=true},label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true);DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){people.filter{it.name.contains(value,true)}.take(8).forEach{DropdownMenuItem(text={Text(it.name)},onClick={onChange(it.name);expanded=false})}}}}
@Composable fun SmallStat(label:String,value:String,modifier:Modifier=Modifier){Card(modifier){Column(Modifier.padding(12.dp)){Text(value,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.bodySmall)}}}
fun currentEntry(entries:List<Entry>,person:String,date:String)=entries.filter{it.person==person && normalizeJalaliDate(it.date)==normalizeJalaliDate(date) && it.createdAt>0L}.maxByOrNull{it.createdAt}
fun addEntry(kind:String,person:String,detail:String,date:String,entries:List<Entry>,onDone:(List<Entry>)->Unit){val dur=when(kind){"داخل سایت"->15;"رفت‌وبرگشت کرمان"->120;"رفت‌وبرگشت بردسیر"->45;"غایب"->1440;else->1440};onDone(entries+Entry(kind,person,"",detail,SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date()),date,0.0,System.currentTimeMillis(),dur))}
fun buildReport(date:String,entries:List<Entry>,drivers:List<Person>,plans:List<DayPlan>,returns:List<ReturnAssignment>):String=buildString{append("هم‌مسیر • گزارش $date\n");entries.filter{it.date==date}.forEach{append("${it.kind}: ${it.person} ${it.detail} ${if(it.kind=="مأموریت")"${it.km} کیلومتر" else ""}\n")};append(buildWeeklyText(plans,date));append(buildReturnText(returns,date))}
fun buildWeeklyText(plans:List<DayPlan>,date:String)=buildString{append("چیدمان رفت $date\n");plans.filter{it.date==date}.forEach{append("${it.driver}: ${it.passengers.joinToString("، ")}\n")}}
fun buildWeeklyTemplateText(plans:List<WeeklyPlan>):String=buildString{append("برنامه هفتگی هم‌مسیر\n");val days=listOf("شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه");days.forEachIndexed{index,day->append("\n$day\n");plans.filter{it.weekday==index}.forEach{append("${it.driver}: ${it.passengers.joinToString("، ")}\n")}}}
fun buildReturnText(items:List<ReturnAssignment>,date:String)=buildString{append("چیدمان برگشت $date\n");items.filter{it.date==date}.forEach{append("${it.passenger} ← ${it.driver}\n")}}
data class AuditEvent(val at:Long,val action:String,val subject:String,val detail:String)
fun loadAudit(p:android.content.SharedPreferences):List<AuditEvent> = try {
    val a=JSONArray(p.getString("audit_events","[]"))
    (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { AuditEvent(it.optLong("at"),it.optString("action"),it.optString("subject"),it.optString("detail")) } }.reversed()
} catch (_:Exception) { emptyList() }

@Composable
fun AuditScreen(prefs:android.content.SharedPreferences, context:Context) {
    val events=remember(prefs.getString("audit_events","[]")) { loadAudit(prefs) }
    Column(Modifier.fillMaxSize()) {
        Text("سوابق تغییرات",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("آخرین ۵۰۰ رویداد ثبت‌شده در همین گوشی",style=MaterialTheme.typography.bodySmall)
        Button(onClick={
            val content=buildString {
                append("سوابق تغییرات هم‌مسیر\n")
                events.forEach { e -> append("${SimpleDateFormat("yyyy/MM/dd HH:mm:ss",Locale.getDefault()).format(Date(e.at))} • ${e.action} • ${e.subject} • ${e.detail}\n") }
            }
            val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,content)
            appendAudit(prefs,"اشتراک سوابق تغییرات","سوابق تغییرات","متن")
            context.startActivity(Intent.createChooser(intent,"اشتراک سوابق تغییرات"))
        },modifier=Modifier.fillMaxWidth().padding(vertical=8.dp)) { Text("اشتراک سوابق تغییرات") }
        if(events.isEmpty()) Text("هنوز رویدادی ثبت نشده است.")
        LazyColumn(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            items(events) { e ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text(e.action,fontWeight=FontWeight.Bold)
                        Text(e.subject)
                        if(e.detail.isNotBlank()) Text(e.detail,style=MaterialTheme.typography.bodySmall)
                        Text(SimpleDateFormat("yyyy/MM/dd  HH:mm:ss",Locale.getDefault()).format(Date(e.at)),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

fun appendAudit(p:android.content.SharedPreferences, action:String, subject:String, detail:String) {
    val old=try { JSONArray(p.getString("audit_events","[]")) } catch (_:Exception) { JSONArray() }
    val next=JSONArray()
    val start=(old.length()-499).coerceAtLeast(0)
    for(i in start until old.length()) next.put(old.getJSONObject(i))
    next.put(JSONObject().put("at",System.currentTimeMillis()).put("action",action).put("subject",subject).put("detail",detail))
    p.edit().putString("audit_events",next.toString()).apply()
}
fun loadPeople(p:android.content.SharedPreferences,key:String):List<Person> = try { val a=JSONArray(p.getString(key,"[]"));(0 until a.length()).map{val o=a.getJSONObject(it);Person(o.optString("name"),o.optString("phone"),o.optString("address"),o.optString("note"))} }catch(_:Exception){emptyList()}
fun loadEntries(p:android.content.SharedPreferences):List<Entry> = try { val a=JSONArray(p.getString("entries","[]"));(0 until a.length()).map{val o=a.getJSONObject(it);Entry(o.optString("kind"),o.optString("person"),o.optString("vehicle"),o.optString("detail"),o.optString("time"),o.optString("date"),o.optDouble("km",0.0),o.optLong("createdAt",0L),o.optInt("durationMinutes",0))} }catch(_:Exception){emptyList()}
fun loadFreeDrivers(p:android.content.SharedPreferences):Set<String> = try { val a=JSONArray(p.getString("manual_free_drivers","[]"));(0 until a.length()).map{a.getString(it)}.toSet() }catch(_:Exception){emptySet()}
fun saveFreeDrivers(p:android.content.SharedPreferences,names:Set<String>){p.edit().putString("manual_free_drivers",JSONArray(names.toList()).toString()).apply()}
fun normalizeJalaliDate(value:String):String { val digits=value.trim().map{when(it){in '۰'..'۹'->'0'+(it-'۰');in '٠'..'٩'->'0'+(it-'٠');else->it}}.joinToString("").replace('-', '/').replace('.', '/');val p=digits.split('/');return if(p.size==3) "%04d/%02d/%02d".format(Locale.US,p[0].toIntOrNull()?:0,p[1].toIntOrNull()?:0,p[2].toIntOrNull()?:0) else digits }
fun parseLocalizedKm(value:String):Double? { val normalized=value.trim().map{when(it){in '۰'..'۹'->'0'+(it-'۰');in '٠'..'٩'->'0'+(it-'٠');'٫'->'.';'٬'->',';else->it}}.joinToString("").replace(",","").replace(" ","");return normalized.toDoubleOrNull()?.takeIf{it.isFinite() && it>=0} }
