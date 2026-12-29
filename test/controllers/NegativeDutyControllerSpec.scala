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

import base.SpecBase
import forms.NegativeDutyFormProvider
import models.{NormalMode, Regime, SelectedReturn, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.{NegativeDutyBroughtForwardInputPage, NegativeDutyPage, SelectReturnPage}
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.NegativeDutyView

import java.time.LocalDate
import scala.concurrent.Future

class NegativeDutyControllerSpec extends SpecBase with MockitoSugar {

  val formProvider = new NegativeDutyFormProvider()
  val form = formProvider()

  def onwardRoute: Call = Call("GET", "/foo")

  val validAnswer: Boolean = true

  val selectedReturn: SelectedReturn = SelectedReturn(1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31))

  def userAnswersWithSelectedReturn: UserAnswers = UserAnswers(userAnswersId).set(SelectReturnPage, selectedReturn).success.value

  lazy val negativeDutyRoute: String =
    routes.NegativeDutyController.onPageLoad(NormalMode).url

  "NegativeDuty Controller" - {

    "must return OK and the correct view for a GET" in {

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithSelectedReturn), regime = Regime.MGD).build()

      running(application) {
        val request = FakeRequest(GET, negativeDutyRoute)
        val result = route(application, request).value
        val view = application.injector.instanceOf[NegativeDutyView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, selectedReturn)(dataRequest(request, userAnswersWithSelectedReturn),
                                                                                 messages(application)
                                                                                ).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {

      val userAnswers =
        userAnswersWithSelectedReturn
          .set(NegativeDutyPage, validAnswer)
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers), regime = Regime.MGD).build()

      running(application) {
        val request = FakeRequest(GET, negativeDutyRoute)
        val result = route(application, request).value
        val view = application.injector.instanceOf[NegativeDutyView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(validAnswer), NormalMode, selectedReturn)(dataRequest(request,
                                                                                                               userAnswersWithSelectedReturn
                                                                                                              ),
                                                                                                   messages(application)
                                                                                                  ).toString
      }
    }

    "must redirect to the next page when valid data is submitted" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithSelectedReturn), regime = Regime.MGD)
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, negativeDutyRoute)
            .withFormUrlEncodedBody("value" -> validAnswer.toString)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "must clear the amount brought forward answer when the answer changes to No" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val userAnswers = userAnswersWithSelectedReturn
        .set(NegativeDutyPage, true)
        .success
        .value
        .set(NegativeDutyBroughtForwardInputPage, BigDecimal(50))
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers), regime = Regime.MGD)
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, negativeDutyRoute)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        val userAnswersCaptor: ArgumentCaptor[UserAnswers] = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(userAnswersCaptor.capture())

        userAnswersCaptor.getValue.get(NegativeDutyBroughtForwardInputPage) mustBe None
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithSelectedReturn), regime = Regime.MGD).build()

      running(application) {
        val request =
          FakeRequest(POST, negativeDutyRoute)
            .withFormUrlEncodedBody("value" -> "invalid value")

        val boundForm = form.bind(Map("value" -> "invalid value"))
        val view = application.injector.instanceOf[NegativeDutyView]
        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode, selectedReturn)(dataRequest(request, userAnswersWithSelectedReturn),
                                                                                      messages(application)
                                                                                     ).toString
      }
    }

    "must return OK and the correct view for a GET when no existing data is found" in {

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithSelectedReturn), regime = Regime.MGD).build()

      running(application) {
        val request = FakeRequest(GET, negativeDutyRoute)
        val result = route(application, request).value
        val view = application.injector.instanceOf[NegativeDutyView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, selectedReturn)(dataRequest(request, userAnswersWithSelectedReturn),
                                                                                 messages(application)
                                                                                ).toString
      }
    }

    "must redirect to the next page when valid data is submitted and no existing data is found" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithSelectedReturn), regime = Regime.MGD)
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, negativeDutyRoute)
            .withFormUrlEncodedBody("value" -> validAnswer.toString)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }
  }
}
