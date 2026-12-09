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

package uk.gov.hmrc.disareturnstestsupportapi.controllers

import play.api.libs.json.{JsValue, Json}
import play.api.mvc.*
import uk.gov.hmrc.disareturnstestsupportapi.connectors.DisaReturnsStubsConnector
import uk.gov.hmrc.disareturnstestsupportapi.controllers.actions.AuthAction
import uk.gov.hmrc.disareturnstestsupportapi.models.ReportingWindowOverrideRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.*
import uk.gov.hmrc.disareturnstestsupportapi.models.validators.ZReferenceValidator
import uk.gov.hmrc.disareturnstestsupportapi.utils.{RequestParser, StrictJsonBodyParser}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class MonthlyReportingWindowOverrideController @Inject() (
  cc:                        ControllerComponents,
  authAction:                AuthAction,
  disaReturnsStubsConnector: DisaReturnsStubsConnector,
  zReferenceValidator:       ZReferenceValidator
)(implicit ec:               ExecutionContext)
    extends AbstractController(cc) {

  def set(zRef: String): Action[JsValue] = Action.async(StrictJsonBodyParser()) { implicit request =>
    val validatedRequest = for {
      overrideRequest <- RequestParser.parseJson[ReportingWindowOverrideRequest](request.body)
      validZRef <- Option(zRef)
                     .filter(ref => ref == ref.trim)
                     .flatMap(zReferenceValidator.normalise)
                     .toRight(BadRequest(Json.toJson[ErrorResponse](InvalidZref)))
    } yield (overrideRequest, validZRef)

    validatedRequest match {
      case Left(errorResult) => Future.successful(errorResult)
      case Right((overrideRequest, validZRef)) =>
        authAction(validZRef)
          .invokeBlock(
            request,
            (authenticatedRequest: Request[JsValue]) => {
              implicit val hc: HeaderCarrier = HeaderCarrierConverter.fromRequest(authenticatedRequest)
              disaReturnsStubsConnector
                .setReportingWindowOverride(overrideRequest, validZRef)
                .map {
                  case true  => NoContent
                  case false => InternalServerError(Json.toJson(InternalServerErr()))
                }
            }
          )
    }
  }
}
