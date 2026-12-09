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

package uk.gov.hmrc.disareturnstestsupportapi.controllers

import play.api.Logging
import play.api.libs.json.{JsValue, Json}
import play.api.mvc.*
import uk.gov.hmrc.disareturnstestsupportapi.config.AppConfig
import uk.gov.hmrc.disareturnstestsupportapi.controllers.actions.AuthAction
import uk.gov.hmrc.disareturnstestsupportapi.models.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.*
import uk.gov.hmrc.disareturnstestsupportapi.models.validators.ZReferenceValidator
import uk.gov.hmrc.disareturnstestsupportapi.service.GenerateMonthlyReportService
import uk.gov.hmrc.disareturnstestsupportapi.utils.{RequestParser, StrictJsonBodyParser}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class GenerateMonthlyReconciliationReportController @Inject() (
  cc:                           ControllerComponents,
  authAction:                   AuthAction,
  generateMonthlyReportService: GenerateMonthlyReportService,
  appConfig:                    AppConfig,
  zReferenceValidator:          ZReferenceValidator
)(implicit ec:                  ExecutionContext)
    extends AbstractController(cc)
    with Logging {

  def generateMonthlyReport(zRef: String): Action[JsValue] =
    Action.async(StrictJsonBodyParser()) { implicit request =>
      implicit val hc: HeaderCarrier =
        HeaderCarrierConverter.fromRequest(request)
      RequestParser.parseJson[GenerateMonthlyReportRequest](request.body) match {
        case Left(errorResult) =>
          Future.successful(errorResult)

        case Right(req) =>
          validateZRef(zRef) match {
            case Left(errorResult) =>
              Future.successful(errorResult)

            case Right(validZRef) =>
              authAction(validZRef)
                .invokeBlock(
                  request,
                  (_: Request[JsValue]) =>
                    generateMonthlyReportService
                      .generateMonthlyReport(req, validZRef)
                      .map {
                        case GenerateMonthlyReconciliationReportResult.Success =>
                          NoContent
                        case GenerateMonthlyReconciliationReportResult.IssueLimitExceeded =>
                          BadRequest(Json.toJson(IssueLimitExceeded(appConfig.monthlyReconciliationReportIssueLimit)))
                        case GenerateMonthlyReconciliationReportResult.Failure =>
                          InternalServerError(Json.toJson(InternalServerErr()))
                      }
                )
                .recover { case e =>
                  logger.error(
                    s"[GenerateMonthlyReconciliationReportController][generateMonthlyReport] Unexpected error zRef=$zRef",
                    e
                  )
                  InternalServerError(Json.toJson(InternalServerErr()))
                }
          }
      }
    }

  private def validateZRef(zRef: String): Either[Result, String] =
    Option(zRef)
      .filter(ref => ref == ref.trim)
      .flatMap(zReferenceValidator.normalise)
      .toRight(BadRequest(Json.toJson[ErrorResponse](InvalidZref)))
}
