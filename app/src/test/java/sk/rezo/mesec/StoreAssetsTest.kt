package sk.rezo.mesec

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import sk.rezo.mesec.ui.theme.MesecTheme
import java.io.File

/**
 * Grafika pre Google Play do app/build/screenshots/store (CI ju nahrá s ostatnými náhľadmi):
 * všetky obrazovky zo ScreenshotTest v pomere 9:16 (1080 × 1920), ikona 512 × 512 a hlavný obrázok 1024 × 500.
 */
@Config(sdk = [36], application = Application::class, qualifiers = "sk-rSK-w360dp-h640dp-xxhdpi")
class StoreAssetsTest : ScreenshotTest() {
    override val outDir = "build/screenshots/store"

    /** Ikona v plnom štvorci; zaoblenie rohov pridá Google Play sám. */
    @Test fun playIcon() {
        val context = RuntimeEnvironment.getApplication()
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(context.getColor(R.color.launcher_background))
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)!!.apply {
            setBounds(0, 0, 512, 512)
            draw(canvas)
        }
        File(outDir).mkdirs()
        File(outDir, "play-icon-512.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** 512 × 250 dp pri xhdpi = 1024 × 500 px. */
    @Config(qualifiers = "sk-rSK-w512dp-h250dp-xhdpi")
    @Test fun featureGraphic() = shoot("play-feature-1024x500") {
        val brand = MesecTheme.brand
        // Vektor ikony má okolo mešca priehľadný okraj (bezpečná zóna 66/108), ten slúži ako medzera k textu
        Row(
            Modifier.fillMaxSize().background(Brush.linearGradient(listOf(brand.headerTop, brand.headerBottom))).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, Modifier.size(180.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("môj Rozpočet", style = MaterialTheme.typography.displaySmall, color = brand.onHeader, maxLines = 1, softWrap = false)
                Text("Rodinný rozpočet, sporenie a kalkulačky", style = MaterialTheme.typography.titleMedium, color = brand.onHeader)
                Text("Údaje zostávajú len vo vašom telefóne", style = MaterialTheme.typography.bodyLarge, color = brand.onHeaderMuted)
            }
        }
    }
}
