package com.dualwork.app.admin

import android.app.Activity
import android.os.Bundle

/**
 * Required on Android 12+ (API 31+) so provisioning finishes cleanly after applying initial policy.
 */
class PolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PolicyConfigurator.applyInitialSetup(this)
        setResult(RESULT_OK, intent)
        finish()
    }
}
