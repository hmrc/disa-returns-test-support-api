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

package uk.gov.hmrc.disareturnstestsupportapi.service

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import uk.gov.hmrc.disareturnstestsupportapi.models.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.callback.MonthlyReconciliationReportCallbackResponse
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.GenerateMonthlyReconciliationReportResult
import uk.gov.hmrc.http.HeaderCarrier
import utils.BaseUnitSpec

import scala.concurrent.Future

class GenerateMonthlyReportServiceSpec extends BaseUnitSpec {

  private val service = new GenerateMonthlyReportService(
    mockDisaReportingStubsConnector,
    mockDisaReturnsConnector
  )

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockDisaReportingStubsConnector, mockDisaReturnsConnector)
  }

  private val request =
    GenerateMonthlyReportRequest(oversubscribed = 1, traceAndMatch = 1, failedEligibility = 1)

  private val zRef                   = "Z123456"
  private val callbackFailureMessage = "Callback boom!"

  "GenerateMonthlyReportService.generateMonthlyReport" should {

    "return Success when generate succeeds and callback succeeds" in {
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Success))

      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(zRef))
        .thenReturn(Future.successful(MonthlyReconciliationReportCallbackResponse.Success))

      val result = service.generateMonthlyReport(request, zRef).futureValue

      result shouldBe GenerateMonthlyReconciliationReportResult.Success
    }

    "return Failure when generate succeeds but callback fails" in {
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Success))

      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(zRef))
        .thenReturn(Future.successful(MonthlyReconciliationReportCallbackResponse.Failure))

      val result = service.generateMonthlyReport(request, zRef).futureValue

      result shouldBe GenerateMonthlyReconciliationReportResult.Failure
    }

    "return Failure when generate fails" in {
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Failure))

      val result = service.generateMonthlyReport(request, zRef).futureValue

      result shouldBe GenerateMonthlyReconciliationReportResult.Failure

      verify(mockDisaReturnsConnector, never())
        .sendMonthlyReconciliationReportCallback(any[String])(any[HeaderCarrier])
    }

    "propagate exception if generate connector throws" in {
      val ex = new RuntimeException("Boom!")
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.failed(ex))

      val thrown = service.generateMonthlyReport(request, zRef).failed.futureValue

      thrown shouldBe ex
      verify(mockDisaReturnsConnector, never())
        .sendMonthlyReconciliationReportCallback(any[String])(any[HeaderCarrier])
    }

    "propagate exception if callback connector throws" in {
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Success))

      val ex = new RuntimeException(callbackFailureMessage)
      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(zRef))
        .thenReturn(Future.failed(ex))

      val thrown = service.generateMonthlyReport(request, zRef).failed.futureValue

      thrown shouldBe ex
    }

    "return IssueLimitExceeded when generate reports hits the record limit" in {
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.IssueLimitExceeded))

      val result = service.generateMonthlyReport(request, zRef).futureValue

      result shouldBe GenerateMonthlyReconciliationReportResult.IssueLimitExceeded

      verify(mockDisaReturnsConnector, never())
        .sendMonthlyReconciliationReportCallback(any[String])(any[HeaderCarrier])
    }

    "return IssueLimitExceeded even if callback connector would have thrown" in {
      when(mockDisaReportingStubsConnector.generateMonthlyReport(request, zRef))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.IssueLimitExceeded))

      val ex = new RuntimeException(callbackFailureMessage)
      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(zRef))
        .thenReturn(Future.failed(ex))

      val result = service.generateMonthlyReport(request, zRef).futureValue

      result shouldBe GenerateMonthlyReconciliationReportResult.IssueLimitExceeded

      verify(mockDisaReturnsConnector, never())
        .sendMonthlyReconciliationReportCallback(any[String])(any[HeaderCarrier])
    }
  }
}
