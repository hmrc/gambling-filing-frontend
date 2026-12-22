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
import config.FrontendAppConfig
import models.{CheckMode, NormalMode, Regime, SelectedReturn, UserAnswers}
import org.scalatestplus.mockito.MockitoSugar
import pages.{CheckYourAnswersReachedPage, SelectReturnPage, UnderDeclaredDutyPage, UnderDeclaredDutyReasonableCarePage}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import views.html.ContactHmrcView

import java.time.LocalDate

class ContactHmrcControllerSpec extends SpecBase with MockitoSugar {

  val selectedReturn: SelectedReturn =
    SelectedReturn(1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31))

  def userAnswersWithSelectedReturn: UserAnswers =
    UserAnswers(userAnswersId)
      .set(SelectReturnPage, selectedReturn)
      .success
      .value

  lazy val contactHmrcRoute: String =
    routes.ContactHmrcController.onPageLoad(NormalMode).url

  lazy val changeContactHmrcRoute: String =
    routes.ContactHmrcController.onPageLoad(CheckMode).url

  "ContactHmrc Controller" - {

    "must return OK and the correct view for a GET in NormalMode" in {

      val application =
        applicationBuilder(
          userAnswers = Some(userAnswersWithSelectedReturn),
          regime      = Regime.MGD
        ).build()

      running(application) {
        val request = FakeRequest(GET, contactHmrcRoute)
        val result = route(application, request).value
        val view = application.injector.instanceOf[ContactHmrcView]
        val appConfig = application.injector.instanceOf[FrontendAppConfig]

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(
            selectedReturn = selectedReturn,
            contactHmrcUrl = appConfig.contactHmrcUrl,
            continueUrl    = controllers.routes.NegativeDutyController.onPageLoad(NormalMode).url
          )(
            request,
            messages(application)
          ).toString
      }
    }

    "must return OK and the correct view for a GET in CheckMode" in {

      val application =
        applicationBuilder(
          userAnswers = Some(
            userAnswersWithSelectedReturn
              .set(UnderDeclaredDutyPage, true)
              .success
              .value
              .set(UnderDeclaredDutyReasonableCarePage, true)
              .success
              .value
              .set(CheckYourAnswersReachedPage, true)
              .success
              .value
          ),
          regime = Regime.MGD
        ).build()

      running(application) {
        val request = FakeRequest(GET, changeContactHmrcRoute)
        val result = route(application, request).value
        val view = application.injector.instanceOf[ContactHmrcView]
        val appConfig = application.injector.instanceOf[FrontendAppConfig]

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(
            selectedReturn = selectedReturn,
            contactHmrcUrl = appConfig.contactHmrcUrl,
            continueUrl    = controllers.routes.CheckYourAnswersController.onPageLoad().url
          )(
            request,
            messages(application)
          ).toString
      }
    }

    "must redirect to SelectReturnController on a GET when no SelectedReturn is found in the session" in {

      val application =
        applicationBuilder(
          userAnswers = None,
          regime      = Regime.MGD
        ).build()

      running(application) {
        val request = FakeRequest(GET, contactHmrcRoute)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.SelectReturnController.onPageLoad().url
      }
    }

    "must redirect to SelectReturnController when UserAnswers exist but SelectedReturn is missing" in {

      val application =
        applicationBuilder(
          userAnswers = Some(UserAnswers(userAnswersId)),
          regime      = Regime.MGD
        ).build()

      running(application) {
        val request = FakeRequest(GET, contactHmrcRoute)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          routes.SelectReturnController.onPageLoad().url
      }
    }
  }
}
