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
import uk.gov.hmrc.disareturnstestsupportapi.connectors.DisaReportingStubsConnector
import uk.gov.hmrc.disareturnstestsupportapi.models.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.GenerateMonthlyReconciliationReportResult
import uk.gov.hmrc.http.*
import utils.BaseUnitSpec
import utils.TestConstants.validZReference

import scala.concurrent.Future

class DisaReportingStubsConnectorSpec extends BaseUnitSpec {

  trait TestSetup {
    clearInvocations(mockRequestBuilder)

    val connector = new DisaReportingStubsConnector(mockAppConfig, mockHttpClient)

    val zref = validZReference
    val body: GenerateMonthlyReportRequest = GenerateMonthlyReportRequest(oversubscribed = 10, traceAndMatch = 20, failedEligibility = 12)
    val testUrl = "http://localhost:12109"

    when(mockAppConfig.disaReportingStubsBaseUrl).thenReturn(testUrl)
    when(mockHttpClient.post(url"$testUrl/monthly/$zref/reconciliation"))
      .thenReturn(mockRequestBuilder)

    when(mockRequestBuilder.withBody(any())(any(), any(), any()))
      .thenReturn(mockRequestBuilder)

    when(mockRequestBuilder.setHeader(any()))
      .thenReturn(mockRequestBuilder)
  }

  "DisaReportingStubsConnector.generateMonthlyReport" should {

    "return Success when the response status is 204" in new TestSetup {
      val httpResponse: HttpResponse = HttpResponse(NO_CONTENT, "")
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Right(httpResponse)))

      val result: GenerateMonthlyReconciliationReportResult = connector.generateMonthlyReport(body, zref).futureValue
      result shouldBe GenerateMonthlyReconciliationReportResult.Success
    }

    Seq(INTERNAL_SERVER_ERROR, BAD_GATEWAY, SERVICE_UNAVAILABLE).foreach { status =>
      s"return Failure after one request when the response status is $status" in new TestSetup {
        val error = UpstreamErrorResponse("downstream unavailable", status)
        when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
          .thenReturn(Future.successful(Left(error)))

        connector.generateMonthlyReport(body, zref).futureValue shouldBe GenerateMonthlyReconciliationReportResult.Failure
        verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
      }
    }

    "propagate an unexpected exception after one request" in new TestSetup {
      val error = new RuntimeException("Timeout")
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.failed(error))

      connector.generateMonthlyReport(body, zref).failed.futureValue shouldBe error
      verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
    }

    "return IssueLimitExceeded when the response status is 400 with code ISSUE_LIMIT_EXCEEDED" in new TestSetup {
      val responseBody: String =
        s"""
          |{
          |  "code": "ISSUE_LIMIT_EXCEEDED",
           |  "message": "Maximum of ${mockAppConfig.monthlyReconciliationReportIssueLimit} issues allowed per report"
          |}
          |""".stripMargin

      val error = UpstreamErrorResponse(s"POST returned $BAD_REQUEST. Response body: '$responseBody'", BAD_REQUEST)
      when(mockRequestBuilder.execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any()))
        .thenReturn(Future.successful(Left(error)))

      val result: GenerateMonthlyReconciliationReportResult = connector.generateMonthlyReport(body, zref).futureValue
      result shouldBe GenerateMonthlyReconciliationReportResult.IssueLimitExceeded
      verify(mockRequestBuilder, times(1)).execute[Either[UpstreamErrorResponse, HttpResponse]](any(), any())
    }
  }
}
