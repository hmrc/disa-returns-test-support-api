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

package controllers

import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import play.api.http.HeaderNames.CONTENT_TYPE
import play.api.http.MimeTypes.JSON
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.disareturnstestsupportapi.controllers.MonthlyReportingWindowOverrideController
import uk.gov.hmrc.disareturnstestsupportapi.models.ReportingWindowOverrideRequest
import utils.BaseUnitSpec
import utils.TestConstants.*

import scala.concurrent.Future

class MonthlyReportingWindowOverrideControllerSpec extends BaseUnitSpec {

  private val controller     = inject[MonthlyReportingWindowOverrideController]
  private val overridePath   = s"/monthly/$validZReference/reporting-window-override"
  private val startDateField = "startDate"
  private val endDateField   = "endDate"
  private val invalidValue   = "invalid"
  private val requestBody = Json.obj(
    startDateField -> reportingWindowStart.toString,
    endDateField   -> reportingWindowEnd.toString
  )

  "MonthlyReportingWindowOverrideController.set" should {
    "store the override using the validated uppercase Z-reference" in {
      authorizationForZRef()
      when(mockDisaReturnsStubsConnector.setReportingWindowOverride(any(), eqTo(validZReference))(any()))
        .thenReturn(Future.successful(true))

      val result = controller.set("z1234")(
        FakeRequest(PUT, "/monthly/z1234/reporting-window-override")
          .withBody(requestBody)
          .withHeaders(CONTENT_TYPE -> JSON)
      )

      status(result) shouldBe NO_CONTENT
      verify(mockDisaReturnsStubsConnector).setReportingWindowOverride(
        eqTo(
          ReportingWindowOverrideRequest(
            reportingWindowStart,
            reportingWindowEnd
          )
        ),
        eqTo(validZReference)
      )(any())
    }

    "reject an invalid date without updating the override" in {
      val result = controller.set(validZReference)(
        FakeRequest(PUT, overridePath)
          .withJsonBody(requestBody ++ Json.obj(startDateField -> invalidValue))
      )

      status(result) shouldBe BAD_REQUEST
      verify(mockDisaReturnsStubsConnector, never()).setReportingWindowOverride(any(), any())(any())
    }

    "reject a start date after the end date without updating the override" in {
      val result = controller.set(validZReference)(
        FakeRequest(PUT, overridePath).withJsonBody(
          Json.obj(
            startDateField -> "2026-09-01T00:00:00Z",
            endDateField   -> reportingWindowEnd.toString
          )
        )
      )

      status(result) shouldBe BAD_REQUEST
      verify(mockDisaReturnsStubsConnector, never()).setReportingWindowOverride(any(), any())(any())
    }

    "reject an invalid Z-reference without updating the override" in {
      val result = controller.set(invalidValue)(
        FakeRequest(PUT, s"/monthly/$invalidValue/reporting-window-override")
          .withBody(requestBody)
          .withHeaders(CONTENT_TYPE -> JSON)
      )

      status(result) shouldBe BAD_REQUEST
      verify(mockDisaReturnsStubsConnector, never()).setReportingWindowOverride(any(), any())(any())
    }

    "return an internal server error when the stub rejects the update" in {
      authorizationForZRef()
      when(mockDisaReturnsStubsConnector.setReportingWindowOverride(any(), any())(any()))
        .thenReturn(Future.successful(false))

      val result = controller.set(validZReference)(
        FakeRequest(PUT, overridePath)
          .withBody(requestBody)
          .withHeaders(CONTENT_TYPE -> JSON)
      )

      status(result) shouldBe INTERNAL_SERVER_ERROR
    }

    "return an internal server error when setting the override fails unexpectedly" in {
      authorizationForZRef()
      when(mockDisaReturnsStubsConnector.setReportingWindowOverride(any(), any())(any()))
        .thenReturn(Future.failed(new RuntimeException("unexpected failure")))

      val result = controller.set(validZReference)(
        FakeRequest(PUT, overridePath)
          .withBody(requestBody)
          .withHeaders(CONTENT_TYPE -> JSON)
      )

      status(result) shouldBe INTERNAL_SERVER_ERROR
    }
  }
}
