package org.rowsaathi

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Writes frame 0 of selected cases as PNG for auditing labels: -e set test -e ids a,b,c */
@RunWith(AndroidJUnit4::class)
class DumpCases {
    @Test fun dump() {
        val args = InstrumentationRegistry.getArguments()
        val ids = (args.getString("ids") ?: return).split(",").toSet()
        val base = if ((args.getString("set") ?: "test") == "test") 5000L else 1000L
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)
        for (c in Cases.generate(base, Cases.POSITIVE + Cases.NEGATIVE)) if (c.id in ids) {
            val b = c.frame(0)
            File(dir, "${c.id}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
