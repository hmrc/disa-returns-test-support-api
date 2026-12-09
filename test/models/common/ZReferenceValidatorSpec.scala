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

package models.common

import uk.gov.hmrc.disareturnstestsupportapi.models.validators.RegexZReferenceValidator
import utils.BaseUnitSpec
import utils.TestConstants.validZReference

class ZReferenceValidatorSpec extends BaseUnitSpec {

  private val validator = new RegexZReferenceValidator

  "ZReferenceValidator.isValid" should {

    "return true for valid ZRef format" in {
      Seq(validZReference, "Z0000", "Z9999", "Z123456").foreach(reference => validator.isValid(reference) shouldBe true)
    }

    "return false for missing Z prefix" in {
      Seq("1234", "A1234", "|1234", "z1234").foreach(reference => validator.isValid(reference) shouldBe false)
    }

    "return false for incorrect length" in {
      Seq("Z123", "Z12345", "Z1234567", "Z12345678").foreach(reference => validator.isValid(reference) shouldBe false)
    }

    "return false for non-numeric suffix" in {
      validator.isValid("Z12A4") shouldBe false
      validator.isValid("Zabcd") shouldBe false
    }

    "return false for empty" in {
      validator.isValid("") shouldBe false
    }
  }

  "ZReferenceValidator.normalise" should {
    "trim and uppercase valid references and reject invalid ones" in {
      validator.normalise(" z1234 ")     shouldBe Some("Z1234")
      validator.normalise(" z123456 ")   shouldBe Some("Z123456")
      validator.normalise(" z12345678 ") shouldBe None
      validator.normalise(null)          shouldBe None
    }
  }
}
