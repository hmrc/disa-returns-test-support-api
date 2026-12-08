/*
 * Copyright 2026 HM Revenue & Customs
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

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import play.api.http.Status.*
import uk.gov.hmrc.disareturnstestsupportapi.connectors.DisaReturnsStubsConnector
import uk.gov.hmrc.disareturnstestsupportapi.models.ReportingWindowOverrideRequest
import uk.gov.hmrc.http.*
import utils.BaseUnitSpec
import utils.TestConstants.*

import scala.concurrent.Future

class DisaReturnsStubsConnectorSpec extends BaseUnitSpec {

  private val emptyResponseBody = ""

  trait TestSetup {
    private val baseUrl = "http://localhost:1204"

    val connector = new DisaReturnsStubsConnector(mockAppConfig, mockHttpClient)
    val request   = ReportingWindowOverrideRequest(reportingWindowStart, reportingWindowEnd)

    when(mockAppConfig.disaReturnsStubsBaseUrl).thenReturn(baseUrl)
    when(mockHttpClient.put(url"$baseUrl/reporting-window-override/$validZReference")).thenReturn(mockRequestBuilder)
    when(mockRequestBuilder.withBody(any())(any(), any(), any())).thenReturn(mockRequestBuilder)
  }

  "DisaReturnsStubsConnector.setReportingWindowOverride" should {
    "return true when the stub accepts the override" in new TestSetup {
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Right(HttpResponse(NO_CONTENT, emptyResponseBody))))

      connector.setReportingWindowOverride(request, validZReference).futureValue shouldBe true
    }

    "return false when the stub returns another successful status" in new TestSetup {
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Right(HttpResponse(OK, emptyResponseBody))))

      connector.setReportingWindowOverride(request, validZReference).futureValue shouldBe false
    }

    "return false after one request on a server error" in new TestSetup {
      val error = UpstreamErrorResponse("downstream unavailable", INTERNAL_SERVER_ERROR)
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Left(error)))

      connector.setReportingWindowOverride(request, validZReference).futureValue shouldBe false
      verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
    }
  }
}
