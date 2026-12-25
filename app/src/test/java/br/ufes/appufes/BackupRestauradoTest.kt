package br.ufes.appufes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.ui.telas.BackupRestaurado
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupRestauradoTest {
    @Test fun avisaUmaVezSoDepoisDeRestaurar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(BackupRestaurado.foiAgora(ctx))
        BackupRestaurado.marcar(ctx)
        assertTrue(BackupRestaurado.foiAgora(ctx))
        assertFalse(BackupRestaurado.foiAgora(ctx))
    }
}
