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

import play.api.Logging
import uk.gov.hmrc.disareturnstestsupportapi.connectors.{DisaReportingStubsConnector, DisaReturnsConnector}
import uk.gov.hmrc.disareturnstestsupportapi.models.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.callback.MonthlyReconciliationReportCallbackResponse
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.GenerateMonthlyReconciliationReportResult
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class GenerateMonthlyReportService @Inject() (
  disaReportingStubsConnector: DisaReportingStubsConnector,
  disaReturnsConnector:        DisaReturnsConnector
)(implicit ec:                 ExecutionContext)
    extends Logging {

  def generateMonthlyReport(
    req:         GenerateMonthlyReportRequest,
    zRef:        String
  )(implicit hc: HeaderCarrier): Future[GenerateMonthlyReconciliationReportResult] =
    disaReportingStubsConnector
      .generateMonthlyReport(req, zRef)
      .flatMap {

        case GenerateMonthlyReconciliationReportResult.Success =>
          disaReturnsConnector
            .sendMonthlyReconciliationReportCallback(zRef)
            .map {
              case MonthlyReconciliationReportCallbackResponse.Success =>
                logger.info(
                  s"[GenerateMonthlyReportService][generateMonthlyReport] Generate report successful zRef=$zRef"
                )
                GenerateMonthlyReconciliationReportResult.Success

              case _ =>
                logger.error(
                  s"[GenerateMonthlyReportService][generateMonthlyReport] Callback failed zRef=$zRef"
                )
                GenerateMonthlyReconciliationReportResult.Failure
            }

        case GenerateMonthlyReconciliationReportResult.IssueLimitExceeded =>
          logger.warn(
            s"[GenerateMonthlyReportService][generateMonthlyReport] Record limit exceeded zRef=$zRef"
          )
          Future.successful(GenerateMonthlyReconciliationReportResult.IssueLimitExceeded)

        case GenerateMonthlyReconciliationReportResult.Failure =>
          logger.error(
            s"[GenerateMonthlyReportService][generateMonthlyReport] Generate report failed zRef=$zRef"
          )
          Future.successful(GenerateMonthlyReconciliationReportResult.Failure)
      }
}
