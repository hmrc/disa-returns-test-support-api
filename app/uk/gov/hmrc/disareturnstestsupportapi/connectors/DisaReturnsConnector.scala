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

package uk.gov.hmrc.disareturnstestsupportapi.connectors

import play.api.Logging
import play.api.http.Status.NO_CONTENT
import uk.gov.hmrc.disareturnstestsupportapi.config.AppConfig
import uk.gov.hmrc.disareturnstestsupportapi.models.callback.MonthlyReconciliationReportCallbackResponse
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.*

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class DisaReturnsConnector @Inject() (
  config:      AppConfig,
  httpClient:  HttpClientV2
)(implicit ec: ExecutionContext)
    extends BaseConnector
    with Logging {

  def sendMonthlyReconciliationReportCallback(zRef: String)(implicit hc: HeaderCarrier): Future[MonthlyReconciliationReportCallbackResponse] = {
    val url = url"${config.disaReturnsBaseUrl}/callback/monthly/$zRef"
    httpClient
      .post(url)
      .executeOrFail
      .map { response =>
        response.status match {
          case NO_CONTENT => MonthlyReconciliationReportCallbackResponse.Success
          case _          => MonthlyReconciliationReportCallbackResponse.Failure
        }
      }
      .recover { case error: UpstreamErrorResponse =>
        logger.error(
          s"[DisaReturnsConnector][sendMonthlyReconciliationReportCallback] Callback failed with unexpected exception: $error",
          error.getCause
        )
        MonthlyReconciliationReportCallbackResponse.Failure
      }
  }
}
