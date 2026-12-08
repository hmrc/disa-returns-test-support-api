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

package connectors

import com.github.tomakehurst.wiremock.client.WireMock.*
import play.api.http.Status.{BAD_REQUEST, SERVICE_UNAVAILABLE}
import play.api.test.Helpers.await
import uk.gov.hmrc.disareturnstestsupportapi.connectors.DisaReportingStubsConnector
import uk.gov.hmrc.disareturnstestsupportapi.models.GenerateMonthlyReportRequest
import uk.gov.hmrc.disareturnstestsupportapi.models.errors.GenerateMonthlyReconciliationReportResult
import utils.BaseIntegrationSpec
import utils.TestConstants.validZReference

class DisaReportingStubsConnectorISpec extends BaseIntegrationSpec {

  private val zRef       = validZReference
  private val reportPath = s"/monthly/$zRef/reconciliation"
  private val reportBody = GenerateMonthlyReportRequest(oversubscribed = 1, traceAndMatch = 2, failedEligibility = 3)

  private lazy val connector = inject[DisaReportingStubsConnector]

  "DisaReportingStubsConnector" should {
    "make one request for a 5xx response" in {
      stubFor(post(urlEqualTo(reportPath)).willReturn(aResponse().withStatus(SERVICE_UNAVAILABLE)))

      await(connector.generateMonthlyReport(reportBody, zRef)) shouldBe GenerateMonthlyReconciliationReportResult.Failure
      verify(1, postRequestedFor(urlEqualTo(reportPath)))
    }

    "make one request for a 4xx response" in {
      stubFor(post(urlEqualTo(reportPath)).willReturn(aResponse().withStatus(BAD_REQUEST).withBody("{}")))

      await(connector.generateMonthlyReport(reportBody, zRef)) shouldBe GenerateMonthlyReconciliationReportResult.Failure
      verify(1, postRequestedFor(urlEqualTo(reportPath)))
    }
  }
}
