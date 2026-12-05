/*
 * Copyright 2025 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package connectors

import org.mockito.ArgumentMatchers.*
import org.mockito.Mockito.*
import play.api.http.Status.*
import uk.gov.hmrc.disareturnstestsupportapi.connectors.DisaReturnsConnector
import uk.gov.hmrc.disareturnstestsupportapi.models.callback.MonthlyReconciliationReportCallbackResponse
import uk.gov.hmrc.http.*
import utils.BaseUnitSpec
import utils.TestConstants.validZReference

import scala.concurrent.Future

class DisaReturnsConnectorSpec extends BaseUnitSpec {

  trait TestSetup {
    clearInvocations(mockRequestBuilder)

    val connector = new DisaReturnsConnector(mockAppConfig, mockHttpClient)

    val zref    = validZReference
    val testUrl = "http://localhost:1200"

    when(mockAppConfig.disaReturnsBaseUrl).thenReturn(testUrl)
    when(mockHttpClient.post(url"$testUrl/callback/monthly/$zref")).thenReturn(mockRequestBuilder)

  }

  "DisaReturnsConnector.sendMonthlyReconciliationReportCallback" should {

    s"return Success when the response status is $NO_CONTENT" in new TestSetup {
      val httpResponse: HttpResponse = HttpResponse(NO_CONTENT, "")
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Right(httpResponse)))

      val result: MonthlyReconciliationReportCallbackResponse = connector.sendMonthlyReconciliationReportCallback(zref).futureValue
      result shouldBe MonthlyReconciliationReportCallbackResponse.Success
      verify(mockRequestBuilder, never()).withBody(any())(any(), any(), any())
    }

    Seq(INTERNAL_SERVER_ERROR, BAD_GATEWAY, SERVICE_UNAVAILABLE).foreach { status =>
      s"return Failure after one request when the response status is $status" in new TestSetup {
        val error = UpstreamErrorResponse("downstream unavailable", status)
        when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
          .thenReturn(Future.successful(Left(error)))

        connector.sendMonthlyReconciliationReportCallback(zref).futureValue shouldBe MonthlyReconciliationReportCallbackResponse.Failure
        verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
      }
    }

    "not retry a non-5xx response" in new TestSetup {
      val error = UpstreamErrorResponse("bad request", BAD_REQUEST)
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Left(error)))

      connector.sendMonthlyReconciliationReportCallback(zref).futureValue shouldBe MonthlyReconciliationReportCallbackResponse.Failure
      verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
    }

    "propagate an unexpected exception after one request" in new TestSetup {
      val error = new RuntimeException("Timeout")
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.failed(error))

      connector.sendMonthlyReconciliationReportCallback(zref).failed.futureValue shouldBe error
      verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
    }
  }
}
