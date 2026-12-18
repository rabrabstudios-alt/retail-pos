package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.CustomerMessagingService
import com.example.model.MessageDeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("SANTRIX", appName)
  }

  @Test
  fun `sms gateway relay response parser handles provider acceptance and rejection accurately`() {
    val okMsg91 = CustomerMessagingService.parseRelayResponse(200, """{"request_id":"req_991","type":"success"}""")
    assertEquals(MessageDeliveryStatus.SENT, okMsg91.status)
    assertEquals("req_991", okMsg91.providerMessageId)

    val okTwilio = CustomerMessagingService.parseRelayResponse(201, """{"sid":"SM12345"}""")
    assertEquals(MessageDeliveryStatus.SENT, okTwilio.status)
    assertEquals("SM12345", okTwilio.providerMessageId)

    val rejectedFast2Sms = CustomerMessagingService.parseRelayResponse(200, """{"return":false,"message":"Invalid DLT template"}""")
    assertEquals(MessageDeliveryStatus.FAILED, rejectedFast2Sms.status)
    assertTrue(rejectedFast2Sms.errorMessage.contains("Invalid DLT template"))
  }
}
