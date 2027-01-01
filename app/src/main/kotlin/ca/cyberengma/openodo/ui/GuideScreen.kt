// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddRoad
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class GuideSection(
    val icon: ImageVector,
    val title: String,
    val steps: List<String>,
)

private val guideSections = listOf(
    GuideSection(
        icon = Icons.Outlined.AddRoad,
        title = "شروع سریع و افزودن خودرو",
        steps = listOf(
            "در اولین اجرا، دکمهٔ «افزودن خودرو» را بزنید و نام خودرو را وارد کنید.",
            "سازنده و مدل را وارد کنید؛ مثلاً پژو و ۲۰۶.",
            "نوع سوخت (سوخت، برقی یا هیبرید) و واحد مسافت، حجم، انرژی و واحد پول را انتخاب کنید.",
            "دکمهٔ «ذخیره» را بزنید. خودروی جدید فعال می‌شود و داشبورد باز می‌شود.",
            "برای جابه‌جایی بین خودروها، به بخش «خودروها» بروید و روی کارت خودرو بزنید.",
        ),
    ),
    GuideSection(
        icon = Icons.Outlined.LocalGasStation,
        title = "ثبت سوخت و شارژ",
        steps = listOf(
            "در داشبورد دکمهٔ «افزودن سوخت» را بزنید یا از بخش «سوابق» گزینهٔ افزودن سوخت را انتخاب کنید.",
            "تاریخ را انتخاب کنید و کیلومترشمار را وارد کنید؛ مثلاً ۱۲۵۰۰۰.",
            "حجم سوخت (یا انرژی شارژ) را وارد کنید؛ مثلاً ۴۵.۵ لیتر.",
            "قیمت واحد یا هزینهٔ کل را وارد کنید؛ دیگری خودکار محاسبه می‌شود.",
            "اگر باک را کامل زده‌اید، گزینهٔ «باک کامل» را روشن نگه دارید تا مصرف سوخت درست محاسبه شود.",
            "برای خودروی هیبرید، نوع سوخت‌گیری (مایع یا برقی) را از بالای فرم انتخاب کنید.",
            "در صورت نیاز پمپ بنزین، گرید سوخت، یادداشت و رسید را اضافه کنید و ذخیره کنید.",
        ),
    ),
    GuideSection(
        icon = Icons.Outlined.Build,
        title = "ثبت هزینه و سرویس",
        steps = listOf(
            "در داشبورد دکمهٔ «هزینه» را بزنید یا از بخش «سوابق» گزینهٔ افزودن هزینه را انتخاب کنید.",
            "دسته‌بندی (سرویس، تعمیر، ارتقا یا سایر) را انتخاب کنید.",
            "یک یا چند نوع سرویس را انتخاب کنید و هزینهٔ هر کدام را وارد کنید.",
            "تاریخ و کیلومترشمار را وارد کنید و در صورت نیاز توضیحات را بنویسید.",
            "اگر کار را تعمیرگاه انجام داده، گزینهٔ «تعمیرگاه» را بزنید و نام آن را وارد کنید.",
            "در صورت نیاز تاریخ گارانتی، یادداشت و رسید را اضافه کنید و ذخیره کنید.",
        ),
    ),
    GuideSection(
        icon = Icons.Outlined.Notifications,
        title = "یادآورها و اعلان‌ها",
        steps = listOf(
            "در بخش «یادآورها» دکمهٔ «افزودن» را بزنید.",
            "نوع سرویس را انتخاب کنید؛ مثلاً تعویض روغن موتور.",
            "فاصلهٔ ماهانه یا فاصلهٔ مسافت (یا هر دو) را وارد کنید؛ مثلاً هر ۶ ماه یا هر ۵۰۰۰ کیلومتر.",
            "یادآور بر اساس آخرین سرویس ثبت‌شده یا لنگر محاسبه می‌شود. با «بازنشانی» موعد را از امروز حساب کنید.",
            "برای دریافت اعلان در اندروید ۱۳ و بالاتر، اجازهٔ اعلان‌ها را از نوار بالای بخش یادآورها فعال کنید.",
            "وضعیت هر یادآور با رنگ و برچسب مشخص است: تأخیر، به‌زودی، به‌موقع، غیرفعال یا بدون لنگر.",
            "برای یادآورهای مسافتی، تاریخ تقریبی رسیدن به موعد از میانگین کیلومتر روزانه شما تخمین زده می‌شود. اگر تاریخچهٔ کافی نباشد، به‌جای تاریخ یک یادداشت کوتاه نشان داده می‌شود.",
        ),
    ),
    GuideSection(
        icon = Icons.Outlined.BarChart,
        title = "آمار و گزارش‌ها",
        steps = listOf(
            "در بخش «آمار»، بازهٔ زمانی (۳ ماه، ۶ ماه، ۱ سال یا ۲ سال) را انتخاب کنید.",
            "هزینهٔ کل شامل هزینهٔ سوخت و همهٔ هزینه‌های ثبت‌شده است.",
            "هزینهٔ روزانه و هزینه به ازای مسافت طی‌شده برای هر بخش نمایش داده می‌شود.",
            "مصرف سوخت فقط از سوخت‌گیری‌های باک کامل و دارای فاصلهٔ معتبر محاسبه می‌شود.",
            "هزینه‌ها به تفکیک دسته‌بندی (سرویس، تعمیر، ارتقا و سایر) نمایش داده می‌شوند.",
            "نمودار میله‌ای روند هزینهٔ ماهانه و نمودار ترکیب هزینه‌ها (سوخت در مقابل سرویس و تعمیر) در بالای صفحه دیده می‌شود.",
            "برای ساخت شناسنامهٔ سرویس خودرو به فارسی، در پایین صفحهٔ آمار دکمهٔ «ذخیرهٔ PDF» یا «اشتراک PDF» را بزنید. این گزارش شامل مشخصات خودرو، کیلومترشمار فعلی، سوابق سرویس و جمع هزینه‌ها است.",
        ),
    ),
    GuideSection(
        icon = Icons.Outlined.Backup,
        title = "پشتیبان JSON و بازیابی",
        steps = listOf(
            "در بخش «تنظیمات» روی «پشتیبان و انتقال داده» بزنید.",
            "برای گرفتن نسخهٔ پشتیبان کامل، دکمهٔ «پشتیبان JSON» را بزنید و محل ذخیره را انتخاب کنید.",
            "فایل JSON شامل همهٔ خودروها، سوخت‌ها، هزینه‌ها، یادآورها و انواع سرویس است.",
            "برای بازگردانی، دکمهٔ «بازیابی JSON» را بزنید و فایل پشتیبان را انتخاب کنید.",
            "توجه: بازیابی JSON داده‌های فعلی برنامه را جایگزین می‌کند؛ قبل از آن پشتیبان بگیرید.",
        ),
    ),
    GuideSection(
        icon = Icons.Outlined.SwapHoriz,
        title = "خروجی و ورود CSV",
        steps = listOf(
            "خروجی CSV سوخت و هزینه برای مشاهده و تحلیل در صفحه‌گسترده است؛ برای بازگردانی کامل کافی نیست.",
            "برای انتقال کامل داده‌ها از پشتیبان JSON استفاده کنید.",
            "برای وارد کردن داده از Drivvo یا Fuelio، دکمهٔ «وارد کردن CSV» را بزنید و فایل را انتخاب کنید.",
            "قالب‌های پشتیبانی‌شده: Drivvo با بخش‌های #Vehicle، #Refueling، #Expense و #Service و Fuelio با بخش‌های ## Vehicle و ## Log.",
            "جداکنندهٔ ویرگول یا نقطه‌ویرگول و کدگذاری UTF-8 با یا بدون BOM پشتیبانی می‌شود.",
            "قبل از اعمال، پیش‌نمایش تعداد سوخت‌ها، هزینه‌ها و هشدارها را بررسی کنید و در صورت نیاز دستهٔ نوع‌های هزینه را مشخص کنید.",
        ),
    ),
    GuideSection(
        icon = Icons.AutoMirrored.Outlined.HelpOutline,
        title = "رفع اشکال سریع",
        steps = listOf(
            "اگر اعلان یادآور نمی‌رسد، اجازهٔ اعلان‌ها را در تنظیمات برنامه روشن کنید و حالت صرفه‌جویی باتری را بررسی کنید.",
            "اگر پیام خطا در فرم می‌بینید، تاریخ، کیلومترشمار، مقدار و هزینه را کامل و عددی وارد کنید.",
            "اگر وارد کردن CSV خطا داد، مطمئن شوید فایل خروجی Drivvo یا Fuelio است و ستون‌های اصلی آن خالی نیست.",
            "اگر عدد کیلومترشمار ثبت نمی‌شود، باید برابر یا بیشتر از آخرین کیلومترشمار ثبت‌شده باشد.",
            "برای انتقال به گوشی جدید، ابتدا پشتیبان JSON بگیرید و در گوشی جدید بازیابی کنید.",
            "همهٔ داده‌ها روی همین دستگاه ذخیره می‌شوند و برنامه به اینترنت نیاز ندارد.",
        ),
    ),
)

@Composable
internal fun GuideScreen(modifier: Modifier, onBack: () -> Unit) {
    ScreenHeader(
        "راهنمای استفاده",
        modifier,
        eyebrow = "خودرویار",
        actions = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
            }
        },
    ) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "guide-intro") {
                Text(
                    "در این راهنما همهٔ بخش‌های خودرویار گام‌به‌گام توضیح داده شده است. برای هر بخش، آیکن اطلاعات کنار عنوان همان صفحه توضیح کوتاه‌تری نشان می‌دهد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(guideSections, key = { it.title }) { section ->
                GuideSectionCard(section)
            }
        }
    }
}

@Composable
private fun GuideSectionCard(section: GuideSection) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        section.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp).size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            section.steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${faDigitsPlain((index + 1).toLong())}.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(step, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
