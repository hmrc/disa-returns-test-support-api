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

package controllers

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import play.api.http.HeaderNames.CONTENT_TYPE
import play.api.http.MimeTypes.JSON
import play.api.libs.json.{JsValue, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.disareturnstestsupportapi.controllers.GenerateMonthlyReconciliationReportController
import uk.gov.hmrc.disareturnstestsupportapi.models.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.callback.MonthlyReconciliationReportCallbackResponse
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.GenerateMonthlyReconciliationReportResult
import utils.BaseUnitSpec
import utils.TestConstants.validZReference

import scala.concurrent.Future

class GenerateMonthlyReconciliationReportControllerSpec extends BaseUnitSpec {

  private val controller = inject[GenerateMonthlyReconciliationReportController]

  val zRef               = validZReference
  private val reportPath = s"/monthly/$zRef/reconciliation"

  private val codeField                  = "code"
  private val messageField               = "message"
  private val internalServerErrorCode    = "INTERNAL_SERVER_ERROR"
  private val internalServerErrorMessage = "There has been an issue processing your request"

  val validRequest: GenerateMonthlyReportRequest = GenerateMonthlyReportRequest(oversubscribed = 5, traceAndMatch = 20, failedEligibility = 6)
  val validJson:    JsValue                      = Json.toJson(validRequest)

  "GenerateMonthlyReconciliationReportController.generateMonthlyReport" should {

    "return 204 NoContent when report generation and the callback succeed" in {
      authorizationForZRef()
      when(mockDisaReportingStubsConnector.generateMonthlyReport(any(), any())(any()))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Success))
      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(any())(any()))
        .thenReturn(Future.successful(MonthlyReconciliationReportCallbackResponse.Success))

      val request = FakeRequest(POST, reportPath)
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(zRef)(request)

      status(result) shouldBe NO_CONTENT
    }

    "return 401 Unauthorised when enrolment zRef doesn't match request zref" in {
      authorizationForZRef("Z2222")
      when(mockDisaReportingStubsConnector.generateMonthlyReport(any(), any())(any()))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Success))
      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(any())(any()))
        .thenReturn(Future.successful(MonthlyReconciliationReportCallbackResponse.Success))

      val request = FakeRequest(POST, reportPath)
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(zRef)(request)

      status(result) shouldBe UNAUTHORIZED
    }

    "return 500 InternalServerError when report generation fails" in {
      authorizationForZRef()
      when(mockDisaReportingStubsConnector.generateMonthlyReport(any(), any())(any()))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Failure))

      val request = FakeRequest(POST, reportPath)
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(zRef)(request)

      status(result)                                    shouldBe INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ codeField).as[String]    shouldBe internalServerErrorCode
      (contentAsJson(result) \ messageField).as[String] shouldBe internalServerErrorMessage
    }

    "return 500 InternalServerError when callback fails" in {
      authorizationForZRef()
      when(mockDisaReportingStubsConnector.generateMonthlyReport(any(), any())(any()))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.Success))
      when(mockDisaReturnsConnector.sendMonthlyReconciliationReportCallback(any())(any()))
        .thenReturn(Future.successful(MonthlyReconciliationReportCallbackResponse.Failure))

      val request = FakeRequest(POST, reportPath)
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(zRef)(request)

      status(result)                                    shouldBe INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ codeField).as[String]    shouldBe internalServerErrorCode
      (contentAsJson(result) \ messageField).as[String] shouldBe internalServerErrorMessage
    }

    "return 400 BadRequest when zRef is invalid" in {
      val invalidzRef = "z123333333"
      authorizationForZRef(invalidzRef)

      val request = FakeRequest(POST, s"/monthly/$invalidzRef/reconciliation")
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(invalidzRef)(request)

      status(result) shouldBe BAD_REQUEST
      val json = contentAsJson(result)
      (json \ codeField).as[String]    shouldBe "INVALID_Z_REFERENCE"
      (json \ messageField).as[String] shouldBe "Z reference is not formatted correctly"
    }

    "return 400 BadRequest when the issue limit is exceeded" in {
      authorizationForZRef()

      when(mockDisaReportingStubsConnector.generateMonthlyReport(any(), any())(any()))
        .thenReturn(Future.successful(GenerateMonthlyReconciliationReportResult.IssueLimitExceeded))

      val request = FakeRequest(POST, reportPath)
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(zRef)(request)

      status(result) shouldBe BAD_REQUEST

      val json = contentAsJson(result)
      (json \ codeField).as[String] shouldBe "ISSUE_LIMIT_EXCEEDED"
      (json \ messageField).as[String] should include(
        s"The maximum number of issues that can be generated in a single report is ${mockAppConfig.monthlyReconciliationReportIssueLimit}. Please reduce the number of requested issues to be generated and try again."
      )
    }

    "return 500 InternalServerError when report generation throws an exception" in {
      authorizationForZRef()
      when(mockDisaReportingStubsConnector.generateMonthlyReport(any(), any())(any()))
        .thenReturn(Future.failed(new RuntimeException("fail")))

      val request = FakeRequest(POST, reportPath)
        .withBody(validJson)
        .withHeaders(CONTENT_TYPE -> JSON)

      val result = controller.generateMonthlyReport(zRef)(request)

      status(result)                                    shouldBe INTERNAL_SERVER_ERROR
      (contentAsJson(result) \ codeField).as[String]    shouldBe internalServerErrorCode
      (contentAsJson(result) \ messageField).as[String] shouldBe internalServerErrorMessage
    }
  }

}
