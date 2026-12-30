package eg.eldabaa.tube

import android.app.Application
import eg.eldabaa.tube.net.OkDownloader
import eg.eldabaa.tube.pure.PureEngine
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        PureEngine.init(this)
        eg.eldabaa.tube.data.AppSettings.init(this)
        NewPipe.init(OkDownloader.instance, Localization("ar", "EG"), ContentCountry("EG"))
    }
}
