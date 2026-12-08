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

import com.github.tomakehurst.wiremock.client.WireMock.{aResponse, noContent}
import play.api.http.HeaderNames.AUTHORIZATION
import play.api.http.Status.*
import play.api.libs.json.{JsValue, Json}
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import play.api.libs.ws.WSResponse
import play.api.test.Helpers.await
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.disareturnstestsupportapi.utils.Constants.{AgentEnrolmentKey, EnrolmentKey}
import utils.BaseIntegrationSpec
import utils.TestConstants.*

private val enrolmentVerificationSetting = "features.enrolment-verification-enabled"
private val agentAuthenticationSetting   = "features.agent-authentication-enabled"

trait AgentAuthorisationBehaviours { self: BaseIntegrationSpec =>

  private val codeField    = "code"
  private val messageField = "message"

  protected val agentClientRelationshipNotFound: JsValue = Json.obj(
    codeField    -> "AGENT_CLIENT_RELATIONSHIP_NOT_FOUND",
    messageField -> s"We are unable to authenticate your access to $validZReference"
  )

  protected val unauthorised: JsValue = Json.obj(codeField -> "UNAUTHORIZED", messageField -> "Unauthorized")

  protected def generateMonthlyReportRequest(): WSResponse = {
    stubGenerateMonthlyReport(noContent, validZReference)
    stubMonthlyCallback(noContent, validZReference)
    await(
      ws.url(s"http://localhost:$port/monthly/$validZReference/reconciliation")
        .withHttpHeaders(AUTHORIZATION -> bearerToken)
        .post(Json.obj("oversubscribed" -> 1, "traceAndMatch" -> 1, "failedEligibility" -> 1))
    )
  }

  protected def monthlyReportingWindowOverrideRequest(): WSResponse = {
    stubMonthlyReportingWindowOverride(aResponse().withStatus(NO_CONTENT), validZReference)
    await(
      ws.url(s"http://localhost:$port/monthly/$validZReference/reporting-window-override")
        .withHttpHeaders(AUTHORIZATION -> bearerToken)
        .put(Json.obj("startDate" -> reportingWindowStart.toString, "endDate" -> reportingWindowEnd.toString))
    )
  }

  protected val endpoints: Seq[(String, () => WSResponse)] = Seq(
    ("generate test reconciliation report", () => generateMonthlyReportRequest()),
    ("reporting window override", () => monthlyReportingWindowOverrideRequest())
  )
  protected def affinityAuthorisationTests(enrolmentCheckEnabled: Boolean): Unit =
    endpoints.foreach { case (name, request) =>
      s"affinity authorisation for $name" should {
        Seq(
          "no enrolment"    -> None,
          "agent enrolment" -> Some(AgentEnrolmentKey),
          "DISA enrolment"  -> Some(EnrolmentKey)
        ).foreach { case (description, enrolmentKey) =>
          s"reject an Individual with $description" in {
            stubAuth(affinityGroup = AffinityGroup.Individual, enrolmentCheckEnabled = enrolmentCheckEnabled, enrolmentKey = enrolmentKey)
            val result = request()
            result.status shouldBe UNAUTHORIZED
            result.json   shouldBe unauthorised
            verifyAgentDelegatedAuthRequested(times = 0)
          }
        }
      }
    }

}

class AgentAuthorisationISpec extends BaseIntegrationSpec with AgentAuthorisationBehaviours {

  affinityAuthorisationTests(enrolmentCheckEnabled = true)

  override def config: Map[String, Any] =
    super.config ++ Map(
      enrolmentVerificationSetting -> true,
      agentAuthenticationSetting   -> true
    )

  endpoints.foreach { case (name, request) =>
    s"the $name endpoint" should {

      "allow an agent with a delegated enrolment matching the requested Z-reference through" in {
        stubAgentAuth(hasDelegatedEnrolment = true)

        request().status shouldBe NO_CONTENT
        verifyAgentDelegatedAuthRequested(times = 1)
      }

      "return 403 AGENT_CLIENT_RELATIONSHIP_NOT_FOUND when the agent does not have a delegated enrolment matching the requested Z-reference" in {
        stubAgentAuth(hasDelegatedEnrolment = false)

        val result = request()

        result.status shouldBe FORBIDDEN
        result.json   shouldBe agentClientRelationshipNotFound
        verifyAgentDelegatedAuthRequested(times = 1)
      }
    }
  }
}

class AgentAuthorisationEnrolmentCheckDisabledISpec extends BaseIntegrationSpec with AgentAuthorisationBehaviours {

  affinityAuthorisationTests(enrolmentCheckEnabled = false)

  override def config: Map[String, Any] =
    super.config ++ Map(
      enrolmentVerificationSetting -> false,
      agentAuthenticationSetting   -> true
    )

  endpoints.foreach { case (name, request) =>
    s"the $name endpoint" should {

      "allow an agent without a delegated enrolment matching the requested Z-reference through when the enrolment check is disabled" in {
        stubAgentAuth(hasDelegatedEnrolment = false, enrolmentCheckEnabled = false)

        request().status shouldBe NO_CONTENT
        verifyAgentDelegatedAuthRequested(times = 0)
      }
    }
  }
}

class AgentAuthorisationDisabledISpec extends BaseIntegrationSpec with AgentAuthorisationBehaviours {

  affinityAuthorisationTests(enrolmentCheckEnabled = true)

  override def config: Map[String, Any] =
    super.config ++ Map(
      enrolmentVerificationSetting -> true,
      agentAuthenticationSetting   -> false
    )

  endpoints.foreach { case (name, request) =>
    s"the $name endpoint" should {

      "return 401 for an agent with a delegated enrolment when agent authentication is disabled" in {
        stubAgentAuth(hasDelegatedEnrolment = true)

        val result = request()

        result.status shouldBe UNAUTHORIZED
        result.json   shouldBe unauthorised
        verifyAgentDelegatedAuthRequested(times = 0)
      }
    }
  }
}

class AgentAuthorisationDisabledWithEnrolmentCheckDisabledISpec extends BaseIntegrationSpec with AgentAuthorisationBehaviours {

  affinityAuthorisationTests(enrolmentCheckEnabled = false)

  override def config: Map[String, Any] =
    super.config ++ Map(
      enrolmentVerificationSetting -> false,
      agentAuthenticationSetting   -> false
    )

  endpoints.foreach { case (name, request) =>
    s"the $name endpoint" should {

      "allow an agent without a delegated enrolment matching the requested Z-reference through when the enrolment check is disabled, even though agent authentication is disabled" in {
        stubAgentAuth(hasDelegatedEnrolment = false, enrolmentCheckEnabled = false)

        request().status shouldBe NO_CONTENT
        verifyAgentDelegatedAuthRequested(times = 0)
      }
    }
  }
}
