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
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001); setContent { RahvarApp() } }
}

data class Person(val name:String, val phone:String, val address:String, val note:String="")
data class Entry(val kind:String, val person:String, val vehicle:String, val detail:String, val time:String, val date:String, val km:Double=0.0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun RahvarApp() {
    val ctx= LocalContext.current
    val prefs= remember { ctx.getSharedPreferences("rahvar_data_v2", Context.MODE_PRIVATE) }
    var tab by remember { mutableStateOf("خانه") }
    var vehicles by remember { mutableStateOf(loadStrings(prefs,"vehicles")) }
    var drivers by remember { mutableStateOf(loadPeople(prefs,"drivers")) }
    var passengers by remember { mutableStateOf(loadPeople(prefs,"passengers")) }
    var entries by remember { mutableStateOf(loadEntries(prefs)) }
    var dayPlans by remember { mutableStateOf(loadDayPlans(prefs)) }
    var returnAssignments by remember { mutableStateOf(loadReturnAssignments(prefs)) }
    var reminders by remember { mutableStateOf(loadReminders(prefs)) }
    var lunchRecords by remember { mutableStateOf(loadLunchRecords(prefs)) }
    var manualFree by remember { mutableStateOf(loadFreeDrivers(prefs)) }
    var dialog by remember { mutableStateOf("") }
    var editPerson by remember { mutableStateOf<Person?>(null) }
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    var vehicleName by remember { mutableStateOf("") }
    val today=SimpleDateFormat("yyyy/MM/dd",Locale("fa","IR")).format(Date())
    val month=today.take(7)
    fun savePeople(key:String,list:List<Person>) { val a=JSONArray(); list.forEach { a.put(JSONObject().put("name",it.name).put("phone",it.phone).put("address",it.address).put("note",it.note)) }; prefs.edit().putString(key,a.toString()).apply() }
    fun saveVehicles() { prefs.edit().putString("vehicles",JSONArray(vehicles).toString()).apply() }
    fun saveEntries() { val a=JSONArray(); entries.forEach { e->a.put(JSONObject().put("kind",e.kind).put("person",e.person).put("vehicle",e.vehicle).put("detail",e.detail).put("time",e.time).put("date",e.date).put("km",e.km)) }; prefs.edit().putString("entries",a.toString()).apply() }
    MaterialTheme(colorScheme=lightColorScheme(primary=androidx.compose.ui.graphics.Color(0xFF175B50))) {
        Scaffold(topBar={ TopAppBar(title={Text("هم‌مسیر",fontWeight=FontWeight.Bold)}, actions={Text(today,Modifier.padding(end=12.dp))}) },
            bottomBar={ Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=4.dp, vertical=3.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)) { listOf("خانه","رهسپار","چیدمان رفت","چیدمان برگشت","یادآوری","ناهار","خودروها","اطلاعات راننده","اطلاعات مسافر","ثبت روزانه","گزارش‌ها").forEach { label-> TextButton(onClick={tab=label}) { Text(label, color=if(tab==label) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines=1) } } } }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize().padding(14.dp)) {
                when(tab) {
                    "خانه" -> {
                        Text("داشبورد",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { SmallStat("راننده",drivers.size.toString(),Modifier.weight(1f)); SmallStat("مسافر",passengers.size.toString(),Modifier.weight(1f)); SmallStat("خودرو",vehicles.size.toString(),Modifier.weight(1f)) }
                        Spacer(Modifier.height(12.dp)); Text("ثبت‌های امروز: ${entries.count{it.date==today}}")
                        Text("اطلاعات تماس و آدرس در بخش‌های جداگانه اطلاعات راننده و اطلاعات مسافر نگهداری می‌شود.",Modifier.padding(top=12.dp),style=MaterialTheme.typography.bodyMedium)
                    }
                    "چیدمان رفت" -> MorningLayoutScreen(today, drivers, passengers, dayPlans) { dayPlans=it; saveDayPlans(prefs,it) }
                    "چیدمان برگشت" -> ReturnLayoutScreen(today, dayPlans, returnAssignments) { returnAssignments=it; saveReturnAssignments(prefs,it) }
                    "یادآوری" -> RemindersScreen(reminders, { reminders=it; saveReminders(prefs,it) }, ctx)
                    "ناهار" -> LunchScreen(today, drivers, lunchRecords) { lunchRecords=it; saveLunchRecords(prefs,it) }
                    "رهسپار" -> {
                        Text("رهسپار",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Text("وضعیت امروز راننده‌ها • $today",style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(bottom=10.dp))
                        if(drivers.isEmpty()) Text("ابتدا راننده‌ها را در بخش اطلاعات راننده ثبت کن.")
                        LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                            items(drivers) { d ->
                                val latest=entries.filter { it.date==today && it.person==d.name }.lastOrNull()
                                val status=if(manualFree.contains(d.name)) "آزاد" else when(latest?.kind) {
                                    "مأموریت" -> "مأموریت"
                                    "رفت‌وبرگشت کرمان" -> "رفت‌وبرگشت کرمان"
                                    "داخل سایت" -> "داخل سایت"
                                    else -> "آزاد"
                                }
                                val statusColor=when(status) {
                                    "مأموریت" -> androidx.compose.ui.graphics.Color(0xFFB45309)
                                    "رفت‌وبرگشت کرمان" -> androidx.compose.ui.graphics.Color(0xFF2563EB)
                                    "داخل سایت" -> androidx.compose.ui.graphics.Color(0xFFEAB308)
                                    else -> androidx.compose.ui.graphics.Color(0xFF64748B)
                                }
                                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=statusColor.copy(alpha=0.07f))) {
                                    Column(Modifier.padding(13.dp)) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                            Text(d.name,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                                            Surface(color=statusColor.copy(alpha=0.15f),shape=MaterialTheme.shapes.large) {
                                                Text(status,color=statusColor,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=11.dp,vertical=6.dp))
                                            }
                                        }
                                        if(latest!=null) {
                                            Text(if(latest.kind=="مأموریت") "مقصد مأموریت: ${latest.detail}" else if(latest.kind=="رفت‌وبرگشت کرمان") "سرویس: رفت‌وبرگشت کرمان" else "سرویس: داخل سایت",
                                                style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(top=6.dp))
                                            if(latest.vehicle.isNotBlank()) Text("خودرو: ${latest.vehicle}",style=MaterialTheme.typography.bodySmall)
                                            Text("ثبت ساعت ${latest.time}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        } else {
                                            Text("امروز هنوز سرویسی برای این راننده ثبت نشده است.",style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=6.dp))
                                        }
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                            TextButton(onClick={ val t=SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date()); entries=entries+Entry("داخل سایت",d.name,"","ثبت سریع از رهسپار",t,today); manualFree=manualFree-d.name; saveFreeDrivers(prefs,manualFree); saveEntries() }) { Text("▣ ثبت داخل سایت") }
                                            TextButton(onClick={manualFree=manualFree+d.name;saveFreeDrivers(prefs,manualFree)}) { Text("علامت‌گذاری فعال") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "خودروها" -> {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text("فهرست خودروها",style=MaterialTheme.typography.headlineSmall); Button(onClick={vehicleName="";dialog="vehicle"}){Text("افزودن +")} }
                        LazyColumn { items(vehicles) { v-> ListItem(headlineContent={Text(v)},trailingContent={TextButton(onClick={vehicles=vehicles-v;saveVehicles()}){Text("حذف")}}) } }
                    }
                    "اطلاعات راننده", "اطلاعات مسافر" -> {
                        val isDriver=tab=="اطلاعات راننده"; val list=if(isDriver) drivers else passengers; val key=if(isDriver) "drivers" else "passengers"
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(if(isDriver) "اطلاعات راننده‌ها" else "اطلاعات مسافرها",style=MaterialTheme.typography.headlineSmall); Button(onClick={editPerson=null;name="";phone="";address="";note="";dialog=key}){Text("افزودن +")} }
                        Text("برای تماس، نام راننده را لمس کن. مشخصات کامل فقط در همین بخش دیده می‌شود.",style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(vertical=8.dp))
                        LazyColumn { items(list) { p-> Card(Modifier.fillMaxWidth().padding(vertical=4.dp)) { Column(Modifier.padding(12.dp)) {
                            Row { Text(p.name,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f)); IconButton(onClick={ if(p.phone.isNotBlank()) ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(p.phone)}"))) }) { Text("☎") } }
                            Text("شماره: ${p.phone}"); if(p.address.isNotBlank()) Text("آدرس: ${p.address}"); if(p.note.isNotBlank()) Text("توضیحات: ${p.note}")
                            Row { TextButton(onClick={editPerson=p;name=p.name;phone=p.phone;address=p.address;note=p.note;dialog=key}){Text("ویرایش")}; TextButton(onClick={ if(isDriver) drivers=drivers-p else passengers=passengers-p;savePeople(key,if(isDriver) drivers else passengers) }){Text("حذف")} }
                        } } } }
                    }
                    "ثبت روزانه" -> {
                        var person by remember { mutableStateOf("") }; var vehicle by remember { mutableStateOf("") }; var detail by remember { mutableStateOf("") }; var time by remember { mutableStateOf(SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date())) }; var kmText by remember { mutableStateOf("") }
                        var kind by remember { mutableStateOf("مأموریت") }
                        Text("ثبت سرویس و مأموریت",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState())) { listOf("رفت‌وبرگشت کرمان","داخل سایت","مأموریت").forEach { k-> FilterChip(selected=kind==k,onClick={kind=k},label={Text(k)},modifier=Modifier.padding(end=5.dp)) } }
                        OutlinedTextField(person,{person=it},label={Text("نام راننده")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(vehicle,{vehicle=it},label={Text("خودرو / پلاک")},modifier=Modifier.fillMaxWidth())
                        if(kind=="مأموریت") OutlinedTextField(kmText,{kmText=it},label={Text("کیلومتر طی‌شده (دستی)")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(detail,{detail=it},label={Text("محل مأموریت / مقصد / توضیحات")},modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(time,{time=it},label={Text("ساعت")},modifier=Modifier.fillMaxWidth())
                        Button(onClick={ val km=parseLocalizedKm(kmText)?:0.0; entries=entries+Entry(kind,person.trim(),vehicle,detail,time,today,km);manualFree=manualFree-person.trim();saveFreeDrivers(prefs,manualFree);saveEntries();person="";vehicle="";detail="";kmText="" },modifier=Modifier.fillMaxWidth().padding(top=8.dp)){Text("ذخیره")}
                        Text("ثبت‌های امروز",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
                        LazyColumn { items(entries.filter{it.date==today}.reversed()) { e-> ListItem(headlineContent={Text("${e.kind} • ${e.person}")}, supportingContent={Text("${e.detail} | ${e.km} کیلومتر | ${e.time}")}) } }
                    }
                    "گزارش‌ها" -> {
                        Text("گزارش ماه جاری",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                        Text("ماه: $month",style=MaterialTheme.typography.bodySmall)
                        val monthly=entries.filter{it.date.startsWith(month)}
                        Text("مأموریت‌ها؛ مرتب‌شده از کمترین کیلومتر به بیشترین",fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=12.dp))
                        val ranking=drivers.map { d-> d.name to monthly.filter{it.kind=="مأموریت"&&it.person==d.name}.sumOf{it.km} }.sortedBy{it.second}
                        ranking.forEachIndexed { i,p-> ListItem(headlineContent={Text("${i+1}. ${p.first}")},trailingContent={Text("${p.second} کیلومتر")}) }
                        Divider(Modifier.padding(vertical=6.dp))
                        listOf("رفت‌وبرگشت کرمان","داخل سایت").forEach { k->
                            Text(k,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=6.dp))
                            drivers.forEach { d-> val count=monthly.count{it.kind==k&&it.person==d.name}; ListItem(headlineContent={Text(d.name)},supportingContent={Text("امروز: ${entries.count{it.date==today&&it.kind==k&&it.person==d.name}}")},trailingContent={Text("ماه: $count")}) }
                        }
                        Text("تعداد هر رفت‌وبرگشت کرمان یک عدد محاسبه می‌شود.",style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=8.dp))
                    }
                }
            }
        }
        if(dialog=="vehicle") AlertDialog(onDismissRequest={dialog=""},title={Text("افزودن خودرو")},text={OutlinedTextField(vehicleName,{vehicleName=it},label={Text("نام خودرو و پلاک")})},confirmButton={TextButton(onClick={if(vehicleName.isNotBlank()){vehicles=vehicles+vehicleName.trim();saveVehicles()};dialog=""}){Text("ذخیره")}},dismissButton={TextButton(onClick={dialog=""}){Text("انصراف")}})
        if(dialog=="drivers"||dialog=="passengers") AlertDialog(onDismissRequest={dialog=""},title={Text(if(dialog=="drivers") "اطلاعات راننده" else "اطلاعات مسافر")},text={Column { OutlinedTextField(name,{name=it},label={Text("نام و نام خانوادگی")});OutlinedTextField(phone,{phone=it},label={Text("شماره تماس")});OutlinedTextField(address,{address=it},label={Text("آدرس")});OutlinedTextField(note,{note=it},label={Text("توضیحات (اختیاری)")}) }},confirmButton={TextButton(onClick={ val p=Person(name.trim(),phone.trim(),address.trim(),note.trim());if(p.name.isNotBlank()){val list=if(dialog=="drivers") drivers else passengers;val updated=if(editPerson==null) list+p else list.map{if(it.name==editPerson!!.name) p else it};if(dialog=="drivers") drivers=updated else passengers=updated;savePeople(dialog,updated)};dialog="" }){Text("ذخیره")}},dismissButton={TextButton(onClick={dialog=""}){Text("انصراف")}})
    }
}

@Composable fun SmallStat(label:String,value:String,modifier:Modifier=Modifier){ Card(modifier){Column(Modifier.padding(12.dp)){Text(value,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);Text(label)}} }
fun loadStrings(p:android.content.SharedPreferences,key:String):List<String> = try { val a=JSONArray(p.getString(key,"[]"));(0 until a.length()).map{a.getString(it)} }catch(_:Exception){emptyList()}
fun loadPeople(p:android.content.SharedPreferences,key:String):List<Person> = try { val a=JSONArray(p.getString(key,"[]"));(0 until a.length()).map{val o=a.getJSONObject(it);Person(o.optString("name"),o.optString("phone"),o.optString("address"),o.optString("note"))} }catch(_:Exception){emptyList()}
fun loadEntries(p:android.content.SharedPreferences):List<Entry> = try { val a=JSONArray(p.getString("entries","[]"));(0 until a.length()).map{val o=a.getJSONObject(it);Entry(o.optString("kind"),o.optString("person"),o.optString("vehicle"),o.optString("detail"),o.optString("time"),o.optString("date"),o.optDouble("km",0.0))} }catch(_:Exception){emptyList()}

fun loadFreeDrivers(p:android.content.SharedPreferences):Set<String> = try {
    val a=JSONArray(p.getString("manual_free_drivers","[]"))
    (0 until a.length()).map{a.getString(it)}.toSet()
}catch(_:Exception){emptySet()}
fun saveFreeDrivers(p:android.content.SharedPreferences,names:Set<String>) {
    p.edit().putString("manual_free_drivers",JSONArray(names.toList()).toString()).apply()
}

fun parseLocalizedKm(value:String):Double? {
    val normalized=value.trim().map { when(it) { in '۰'..'۹' -> '0'+(it-'۰'); in '٠'..'٩' -> '0'+(it-'٠'); '٫' -> '.'; '٬' -> ','; else -> it } }.joinToString("").replace(",","").replace(" ","")
    return normalized.toDoubleOrNull()
}
