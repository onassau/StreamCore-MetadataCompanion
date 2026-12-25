package nl.streamcore.metadata.tmdb

import android.app.Application

class CompanionApp:Application(){
    override fun onCreate(){super.onCreate();DemoMode.attach(this)}
}
