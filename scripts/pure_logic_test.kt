import java.time.LocalDate
import java.util.Locale
data class Person(val name:String,val phone:String,val address:String,val note:String="")
data class DayPlan(val date:String,val driver:String,val passengers:List<String>)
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

fun normalizePersonSearch(value: String): String = value.trim().lowercase(Locale.ROOT)
    .replace('ي', 'ی').replace('ك', 'ک')
    .replace(Regex("\\s+"), " ")


fun personMatchesQuery(person: Person, query: String): Boolean {
    val q = normalizePersonSearch(query)
    if (q.isBlank()) return true
    return listOf(person.name, person.phone, person.address, person.note)
        .any { normalizePersonSearch(it).contains(q) }
}

fun normalizeJalaliDate(value:String):String { val digits=value.trim().map{when(it){in '۰'..'۹'->'0'+(it-'۰');in '٠'..'٩'->'0'+(it-'٠');else->it}}.joinToString("").replace('-', '/').replace('.', '/');val p=digits.split('/');return if(p.size==3) "%04d/%02d/%02d".format(Locale.US,p[0].toIntOrNull()?:0,p[1].toIntOrNull()?:0,p[2].toIntOrNull()?:0) else digits }

fun parseLocalizedKm(value:String):Double? { val normalized=value.trim().map{when(it){in '۰'..'۹'->'0'+(it-'۰');in '٠'..'٩'->'0'+(it-'٠');'٫'->'.';'٬'->',';else->it}}.joinToString("").replace(",","").replace(" ","");return normalized.toDoubleOrNull()?.takeIf{it.isFinite() && it>=0} }
fun main(){
 check(gregorianToJalali(2026,3,21)==Triple(1405,1,1));check(gregorianToJalali(2025,3,21)==Triple(1404,1,1));check(gregorianToJalali(2024,3,20)==Triple(1403,1,1));check(jalaliToGregorian(1405,1,1)==Triple(2026,3,21))
 check(isValidJalaliDate("۱۴۰۵/۰۱/۰۱"));check(!isValidJalaliDate("۱۴۰۵/۱۲/۳۰"));check(normalizeJalaliDate("۱۴۰۵-۱-۲")=="1405/01/02")
 check(parseLocalizedKm("۱٬۲۳۴٫۵")==1234.5);check(parseLocalizedKm("-2")==null)
 check(personMatchesQuery(Person("علی رضایی","0912","کرمان","راننده"),"رضایی"));check(personMatchesQuery(Person("علي رضايي","0912","کرمان","راننده"),"علی"));check(!personMatchesQuery(Person("علی رضایی","0912","کرمان","راننده"),"محمد"))
 val ps=(1..7).map{Person("مسافر$it","","آدرس$it")};val ds=(1..3).map{Person("راننده$it","","آدرس")};val plan=suggestMorningPlans("1405/01/01",ds,ps)
 check(plan.sumOf{it.passengers.size}==7);check(plan.all{it.passengers.size<=3});check(plan.flatMap{it.passengers}.distinct().size==7)
 println("PASS: 15 pure-logic assertions (Jalali dates, validation, km parsing, Persian search, 3-seat assignment)")
}