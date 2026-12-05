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

import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.http.Fault
import play.api.http.HeaderNames.{AUTHORIZATION, CONTENT_TYPE}
import play.api.http.MimeTypes.JSON
import play.api.http.Status.*
import play.api.libs.json.{JsValue, Json}
import play.api.libs.ws.WSResponse
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import play.api.libs.ws.DefaultBodyWritables.writeableOf_String
import play.api.test.Helpers.await
import utils.BaseIntegrationSpec
import utils.TestConstants.{bearerToken, validZReference}

class GenerateMonthlyReconciliationReportControllerISpec extends BaseIntegrationSpec {

  val zRef        = validZReference
  val invalidZRef = "1234"

  private val codeField          = "code"
  private val messageField       = "message"
  private val errorsField        = "errors"
  private val pathField          = "path"
  private val oversubscribedPath = "/oversubscribed"

  private val internalServerErrorCode    = "INTERNAL_SERVER_ERROR"
  private val internalServerErrorMessage = "There has been an issue processing your request"
  private val validationFailureCode      = "VALIDATION_FAILURE"
  private val badRequestMessage          = "Bad request"
  private val emptyPayloadCode           = "EMPTY_PAYLOAD"
  private val emptyPayloadMessage =
    "The payload is empty. Please ensure the request body contains a valid JSON payload before resubmitting."

  val validJsonBody: String =
    """
      |{
      |  "oversubscribed": 10,
      |  "traceAndMatch": 5,
      |  "failedEligibility": 3
      |}
    """.stripMargin

  val invalidJsonBody: String =
    """
      |{
      |  "oversubscribeddddd": 10,
      |  "traceAndMatch": 5,
      |  "failedEligibility": 3
      |}
    """.stripMargin

  val validParsedJson:   JsValue = Json.parse(validJsonBody)
  val invalidParsedJson: JsValue = Json.parse(invalidJsonBody)

  "POST /monthly/:zRef/reconciliation" should {

    "return 204 NoContent when report generation and the callback succeed" in {
      stubAuth()
      stubGenerateMonthlyReport(noContent, zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRequest(zRef = zRef, body = validParsedJson)

      result.status shouldBe NO_CONTENT
    }

    "return 204 NoContent when lowercase ZRef supplied" in {
      stubAuth()
      stubGenerateMonthlyReport(noContent, zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRequest(zRef = zRef.toLowerCase, body = validParsedJson)

      result.status shouldBe NO_CONTENT
    }

    "return 500 InternalServerError when callback fails" in {
      stubAuth()
      stubGenerateMonthlyReport(noContent, zRef)
      stubMonthlyCallback(serverError, zRef)

      val result = generateRequest(zRef = zRef, body = validParsedJson)

      result.status shouldBe INTERNAL_SERVER_ERROR
    }

    "return 500 InternalServerError when report generation fails" in {
      stubAuth()
      stubGenerateMonthlyReport(serverError, zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRequest(zRef = zRef, body = validParsedJson)

      result.status                           shouldBe INTERNAL_SERVER_ERROR
      (result.json \ codeField).as[String]    shouldBe internalServerErrorCode
      (result.json \ messageField).as[String] shouldBe internalServerErrorMessage
    }

    "return 500 InternalServerError when report generation throws an exception" in {
      stubAuth()
      stubGenerateMonthlyReport(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER), zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRequest(zRef = zRef, body = validParsedJson)

      result.status                           shouldBe INTERNAL_SERVER_ERROR
      (result.json \ codeField).as[String]    shouldBe internalServerErrorCode
      (result.json \ messageField).as[String] shouldBe internalServerErrorMessage
    }

    "return 400 BadRequest for invalid oversubscribed field" in {
      stubAuth()
      val result = generateRequest(zRef = zRef, body = invalidParsedJson)

      result.status shouldBe BAD_REQUEST

      (result.json \ codeField).as[String]    shouldBe validationFailureCode
      (result.json \ messageField).as[String] shouldBe badRequestMessage

      val errors = (result.json \ errorsField).as[Seq[JsValue]]
      (errors.head \ codeField).as[String]    shouldBe "MISSING_FIELD"
      (errors.head \ messageField).as[String] shouldBe "This field is required"
      (errors.head \ pathField).as[String]    shouldBe oversubscribedPath

    }
    "return 400 BadRequest for invalid oversubscribed field when the value is less than zero" in {
      stubAuth()
      val invalidJsonBody: String =
        """
          |{
          |  "oversubscribed": -10,
          |  "traceAndMatch": 5,
          |  "failedEligibility": 3
          |}
    """.stripMargin

      val result = generateRequest(zRef = zRef, body = Json.parse(invalidJsonBody))

      result.status shouldBe BAD_REQUEST

      (result.json \ codeField).as[String]    shouldBe validationFailureCode
      (result.json \ messageField).as[String] shouldBe badRequestMessage

      val errors = (result.json \ errorsField).as[Seq[JsValue]]
      (errors.head \ codeField).as[String]    shouldBe "VALIDATION_ERROR"
      (errors.head \ messageField).as[String] shouldBe "This field must be greater than or equal to 0"
      (errors.head \ pathField).as[String]    shouldBe oversubscribedPath

    }

    "return 400 BadRequest when validation fails for zRef" in {
      stubAuth(invalidZRef)
      val result = generateRequest(zRef = invalidZRef, body = validParsedJson)

      result.status                           shouldBe BAD_REQUEST
      (result.json \ codeField).as[String]    shouldBe "INVALID_Z_REFERENCE"
      (result.json \ messageField).as[String] shouldBe "Z reference is not formatted correctly"
    }

    "return 400 BadRequest when validation fails when an empty request body is submitted" in {
      stubAuth()
      stubGenerateMonthlyReport(noContent, zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRawRequest(zRef = zRef, body = "")

      result.status                           shouldBe BAD_REQUEST
      (result.json \ codeField).as[String]    shouldBe emptyPayloadCode
      (result.json \ messageField).as[String] shouldBe emptyPayloadMessage
    }

    "return 400 BadRequest when validation fails when a whitespace request body is submitted" in {
      stubAuth()
      stubGenerateMonthlyReport(noContent, zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRawRequest(zRef = zRef, body = "   \n\t  ")

      result.status                           shouldBe BAD_REQUEST
      (result.json \ codeField).as[String]    shouldBe emptyPayloadCode
      (result.json \ messageField).as[String] shouldBe emptyPayloadMessage
    }

    "return 400 BadRequest when malformed JSON is submitted" in {
      stubAuth()
      stubGenerateMonthlyReport(noContent, zRef)
      stubMonthlyCallback(noContent, zRef)

      val result = generateRawRequest(zRef = zRef, body = """{"oversubscribed": MALFORMED}""")

      result.status                           shouldBe BAD_REQUEST
      (result.json \ codeField).as[String]    shouldBe "MALFORMED_JSON"
      (result.json \ messageField).as[String] shouldBe "Request body contains malformed JSON"
    }

    "return 400 BadRequest when the record limit is exceeded" in {
      stubAuth()
      stubGenerateMonthlyReport(
        badRequest(),
        zRef,
        Some("""{"code":"ISSUE_LIMIT_EXCEEDED","message":"You have exceeded the maximum allowed issues per reconciliation report"}""")
      )

      val result = generateRequest(zRef = zRef, body = validParsedJson)

      result.status                        shouldBe BAD_REQUEST
      (result.json \ codeField).as[String] shouldBe "ISSUE_LIMIT_EXCEEDED"
      (result.json \ messageField).as[String] shouldBe
        s"The maximum number of issues that can be generated in a single report is ${appConfig.monthlyReconciliationReportIssueLimit}. Please reduce the number of requested issues to be generated and try again."
    }

    "return 401 UNAUTHORIZED when zref doesn't match enrolment" in {
      stubAuth("11111")
      val result = generateRequest(zRef = zRef, body = validParsedJson)

      result.status                           shouldBe UNAUTHORIZED
      (result.json \ codeField).as[String]    shouldBe "UNAUTHORIZED"
      (result.json \ messageField).as[String] shouldBe "Z-Ref does not match enrolment."
    }
  }

  private def reportUrl(zRef: String): String = s"http://localhost:$port/monthly/$zRef/reconciliation"

  def generateRequest(
    zRef: String,
    body: JsValue
  ): WSResponse =
    await(
      ws.url(reportUrl(zRef))
        .withHttpHeaders(AUTHORIZATION -> bearerToken)
        .withFollowRedirects(follow = false)
        .post(body)
    )

  def generateRawRequest(
    zRef: String,
    body: String
  ): WSResponse =
    await(
      ws.url(reportUrl(zRef))
        .withHttpHeaders(AUTHORIZATION -> bearerToken, CONTENT_TYPE -> JSON)
        .withFollowRedirects(follow = false)
        .post(body)
    )
}
