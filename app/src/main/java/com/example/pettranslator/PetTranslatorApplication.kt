package com.example.pettranslator

import android.app.Application
import com.example.pettranslator.data.membership.MembershipPlansRepository
import com.example.pettranslator.data.membership.RemoteMembershipPlansRepository
import java.io.File

class PetTranslatorApplication : Application() {
    lateinit var membershipPlansRepository: MembershipPlansRepository
        private set

    override fun onCreate() {
        super.onCreate()
        membershipPlansRepository = RemoteMembershipPlansRepository()
        // Runs once per process, before any new capture can exist. Clean only our own orphan PCM files.
        File(cacheDir, "pet_recordings").listFiles()?.filter {
            it.isFile && it.name.startsWith("capture_") && it.extension == "pcm"
        }?.forEach { it.delete() }
    }
}
