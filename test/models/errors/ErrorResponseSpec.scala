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

package models.errors

import play.api.libs.json.Json
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.*
import uk.gov.hmrc.disareturnstestsupportapi.models.validators.FailureResponseValidator
import utils.BaseUnitSpec

class ErrorResponseSpec extends BaseUnitSpec {

  private val codeField    = "code"
  private val messageField = "message"
  private val errorsField  = "errors"
  private val pathField    = "path"

  private val internalServerErrorCode    = "INTERNAL_SERVER_ERROR"
  private val internalServerErrorMessage = "There has been an issue processing your request"
  private val validationFailureCode      = "VALIDATION_FAILURE"
  private val badRequestMessage          = "Bad request"
  private val validationErrorCode        = "VALIDATION_ERROR"
  private val zReferenceError            = FieldValidationError(validationErrorCode, "ZReference did not match expected format", "/zRef")
  private val monthError                 = FieldValidationError(validationErrorCode, "Month did not match expected format", "/month")

  "ErrorResponse" should {
    "serialize InternalServerErr with default values" in {
      val err  = InternalServerErr()
      val json = Json.toJson(err)

      (json \ codeField).as[String]    shouldBe internalServerErrorCode
      (json \ messageField).as[String] shouldBe internalServerErrorMessage
    }

    "deserialize InternalServerErr from JSON" in {
      val json = Json.obj(
        codeField    -> internalServerErrorCode,
        messageField -> internalServerErrorMessage
      )

      val result = json.as[InternalServerErr]
      result.code    shouldBe internalServerErrorCode
      result.message shouldBe internalServerErrorMessage
    }

    "serialize FailureResponseValidator correctly" in {
      val response = FailureResponseValidator(
        errors = Seq(zReferenceError, monthError)
      )

      val json = Json.toJson(response)
      (json \ codeField).as[String]                           shouldBe validationFailureCode
      (json \ messageField).as[String]                        shouldBe badRequestMessage
      (json \ errorsField).as[Seq[FieldValidationError]].size shouldBe 2
    }

    "deserialize FailureResponseValidator from JSON" in {
      val json = Json.obj(
        codeField    -> validationFailureCode,
        messageField -> badRequestMessage,
        errorsField -> Json.arr(
          Json.obj(codeField -> zReferenceError.code, messageField -> zReferenceError.message, pathField -> zReferenceError.path),
          Json.obj(codeField -> monthError.code, messageField      -> monthError.message, pathField      -> monthError.path)
        )
      )

      val result = json.as[FailureResponseValidator]
      result.code    shouldBe validationFailureCode
      result.message shouldBe badRequestMessage
      result.errors    should contain allOf (zReferenceError, monthError)
    }
  }
}
