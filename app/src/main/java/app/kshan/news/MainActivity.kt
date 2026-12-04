package app.kshan.news

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import app.kshan.news.ui.NewsScreen
import app.kshan.news.ui.openArticle
import app.kshan.news.ui.theme.KshanTheme
import app.kshan.news.widget.HeadlinesWidget
import app.kshan.news.widget.Widgets
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            KshanTheme {
                NewsScreen()
            }
        }
        // Only on a fresh start, so turning the phone doesn't open the story again.
        if (savedInstanceState == null) openStoryFromWidget(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openStoryFromWidget(intent)
    }

    /** A tap on a widget headline: open that story. Only stories the widget showed can open. */
    private fun openStoryFromWidget(intent: Intent?) {
        if (intent?.action != HeadlinesWidget.ACTION_OPEN_STORY) return
        val id = intent.getStringExtra(HeadlinesWidget.EXTRA_STORY_ID) ?: return
        intent.removeExtra(HeadlinesWidget.EXTRA_STORY_ID)
        lifecycleScope.launch {
            val story = Widgets.story(this@MainActivity, id) ?: return@launch
            openArticle(this@MainActivity, story.link)
        }
    }
}
