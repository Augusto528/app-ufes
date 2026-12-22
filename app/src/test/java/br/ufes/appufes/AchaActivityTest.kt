package br.ufes.appufes

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import br.ufes.appufes.ui.achaActivity
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AchaActivityTest {
    @Test fun desembrulhaContextosDeDialog() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        val embrulhado = ContextThemeWrapper(ContextWrapper(activity), android.R.style.Theme)
        assertSame(activity, embrulhado.achaActivity())
        assertSame(activity, activity.achaActivity())
    }

    @Test fun semActivityDevolveNuloSemTravar() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        assertNull(app.achaActivity())
    }
}
