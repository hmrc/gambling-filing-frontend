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

package controllers.actions

import base.SpecBase
import models.requests.OptionalDataRequest
import models.{Regime, SelectedReturn, UserAnswers}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify}
import org.scalatestplus.mockito.MockitoSugar
import pages.SelectReturnPage
import play.api.mvc.Result
import play.api.mvc.Results.Ok
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository

import java.time.LocalDate
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class TabCheckActionSpec extends SpecBase with MockitoSugar {

  class Harness extends TabCheckActionImpl {
    def callFilter[A](request: OptionalDataRequest[A]): Future[Option[Result]] = filter(request)
  }

  val selectedReturn: SelectedReturn = SelectedReturn(1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31))

  def userAnswersWithSelectedReturn: UserAnswers = emptyUserAnswers.set(SelectReturnPage, selectedReturn).success.value

  "Tab Check Action" - {

    "must continue when the client and return are the same as in the form" in {

      val request = FakeRequest().withFormUrlEncodedBody("tabRegNum" -> "regNum123", "tabConsecNo" -> "1")
      val action = new Harness

      val result = action.callFilter(OptionalDataRequest(request, "regNum123", Regime.MGD, Some(userAnswersWithSelectedReturn))).futureValue

      result mustBe None
    }

    "must redirect to access denied when the client was changed in another tab" in {

      val request = FakeRequest().withFormUrlEncodedBody("tabRegNum" -> "regNum456", "tabConsecNo" -> "1")
      val action = new Harness

      val result = action.callFilter(OptionalDataRequest(request, "regNum123", Regime.MGD, Some(userAnswersWithSelectedReturn))).map(_.value)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual controllers.routes.AccessDeniedController.onPageLoad().url
    }

    "must redirect to access denied when the return was changed in another tab" in {

      val request = FakeRequest().withFormUrlEncodedBody("tabRegNum" -> "regNum123", "tabConsecNo" -> "2")
      val action = new Harness

      val result = action.callFilter(OptionalDataRequest(request, "regNum123", Regime.MGD, Some(userAnswersWithSelectedReturn))).map(_.value)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual controllers.routes.AccessDeniedController.onPageLoad().url
    }
  }

  "Journey Tab Check Action" - {

    "must continue when the client and return are the same as in the form" in {

      val request = FakeRequest().withFormUrlEncodedBody("tabRegNum" -> "regNum123", "tabConsecNo" -> "1")
      val action = new JourneyTabCheckAction(new TabCheckActionImpl, new JourneyCompleteActionImpl(mock[SessionRepository]))
      val optionalDataRequest = OptionalDataRequest(request, "regNum123", Regime.MGD, Some(userAnswersWithSelectedReturn))

      val result = action.invokeBlock(optionalDataRequest, _ => Future.successful(Ok))

      status(result) mustEqual OK
    }

    "must check the tab before the journey complete action clears the answers" in {

      val sessionRepository = mock[SessionRepository]
      val request = FakeRequest().withFormUrlEncodedBody("tabRegNum" -> "regNum456", "tabConsecNo" -> "1")
      val action = new JourneyTabCheckAction(new TabCheckActionImpl, new JourneyCompleteActionImpl(sessionRepository))
      val userAnswers = Some(userAnswersWithSelectedReturn.copy(journeyComplete = true))

      val result = action.invokeBlock(OptionalDataRequest(request, "regNum123", Regime.MGD, userAnswers), _ => Future.successful(Ok))

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual controllers.routes.AccessDeniedController.onPageLoad().url
      verify(sessionRepository, never()).set(any[UserAnswers])
    }
  }
}
