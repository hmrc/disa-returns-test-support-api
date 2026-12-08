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

package uk.gov.hmrc.disareturnstestsupportapi.config

import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import javax.inject.{Inject, Singleton}

@Singleton
class AppConfig @Inject() (config: ServicesConfig) {

  lazy val disaReturnsBaseUrl:                    String  = config.baseUrl("disa-returns")
  lazy val disaReturnsStubsBaseUrl:               String  = config.baseUrl("disa-returns-stubs")
  lazy val disaReportingStubsBaseUrl:             String  = config.baseUrl("disa-reporting-stubs")
  lazy val monthlyReconciliationReportIssueLimit: Int     = config.getInt("reportIssueLimit")
  lazy val agentAuthenticationEnabled:            Boolean = config.getBoolean("features.agent-authentication-enabled")

}
