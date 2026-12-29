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
import models.DeclaredSubmissionTestData.{validResponseDeclaredSubmission, zeroResponseDeclaredSubmission}
import models.{SelectedReturn, SubmissionResult, SubmitReturnRequest, UserAnswers}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.*
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.GamblingService
import uk.gov.hmrc.http.HeaderCarrier
import views.html.DeclareAndSubmitView

import java.time.LocalDate
import scala.concurrent.Future

class DeclareAndSubmitControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val selectedReturn: SelectedReturn = SelectedReturn(1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31))

  lazy val backUrl = Some(routes.CheckYourAnswersController.onPageLoad().url)

  def userAnswersWithData: UserAnswers =
    UserAnswers(userAnswersId)
      .set(SelectReturnPage, selectedReturn)
      .success
      .value
      .set(MgdLowerRatePage, BigDecimal(-5.56))
      .success
      .value
      .set(MgdStandardRatePage, BigDecimal(-44.44))
      .success
      .value
      .set(MgdHigherRatePage, BigDecimal(-83.33))
      .success
      .value
      .set(TotalUnderDeclaredDutyPage, BigDecimal(7.77))
      .success
      .value
      .set(NegativeDutyBroughtForwardInputPage, BigDecimal(-1.99))
      .success
      .value

  def completeUserAnswersWithData: UserAnswers =
    userAnswersWithData
      .set(MachinesAvailablePage, 10L)
      .success
      .value
      .set(NetTakingsLowerRatePage, true)
      .success
      .value
      .set(NetTakingsLowerPage, BigDecimal(100))
      .success
      .value
      .set(NetTakingsStandardRatePage, true)
      .success
      .value
      .set(NetTakingsStandardPage, BigDecimal(100))
      .success
      .value
      .set(NetTakingsHigherRatePage, true)
      .success
      .value
      .set(NetTakingsHigherPage, BigDecimal(100))
      .success
      .value
      .set(UnderDeclaredDutyPage, true)
      .success
      .value
      .set(UnderDeclaredDutyReasonableCarePage, false)
      .success
      .value
      .set(UnderDeclaredDutyLimitsPage, true)
      .success
      .value
      .set(NegativeDutyPage, true)
      .success
      .value

  lazy val declareAndSubmitRoute: String = routes.DeclareAndSubmitController.onPageLoad().url

  "DeclareAndSubmit Controller" - {

    "must return OK and the correct view for a GET when all required answers are complete" in {

      val application = applicationBuilder(userAnswers = Some(completeUserAnswersWithData)).build()

      running(application) {
        val request = FakeRequest(GET, declareAndSubmitRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[DeclareAndSubmitView]

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(backUrl, selectedReturn, validResponseDeclaredSubmission)(dataRequest(request, completeUserAnswersWithData),
                                                                         messages(application)
                                                                        ).toString
      }
    }

    "must redirect to Check Your Answers for a GET when required answers are missing" in {

      val userAnswersWithNoData = UserAnswers(userAnswersId).set(SelectReturnPage, selectedReturn).success.value

      val application = applicationBuilder(userAnswers = Some(userAnswersWithNoData)).build()

      running(application) {
        val request = FakeRequest(GET, declareAndSubmitRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual routes.CheckYourAnswersController.onPageLoad().url
      }
    }

    "must submit the return, store the submission result and redirect to the next page when page is submitted" in {

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any[UserAnswers])).thenReturn(Future.successful(true))

      val mockService = mock[GamblingService]
      when(mockService.submitReturn(any[String], any[SubmitReturnRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(SubmissionResult("4JTF BAXM GJXS TKM", "2025-03-31T10:15:30Z")))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithData))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[GamblingService].toInstance(mockService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, declareAndSubmitRoute).withSession("sessionId" -> "session-id-value")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url

        val userAnswersCaptor = org.mockito.ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(userAnswersCaptor.capture())
        userAnswersCaptor.getValue.get(SubmissionResultPage).value mustEqual
          SubmissionResult("4JTF BAXM GJXS TKM", "2025-03-31T10:15:30Z")

        val requestCaptor = org.mockito.ArgumentCaptor.forClass(classOf[SubmitReturnRequest])
        verify(mockService).submitReturn(any[String], requestCaptor.capture())(any[HeaderCarrier])
        requestCaptor.getValue.sessionId mustEqual "session-id-value"
      }
    }

    "must return OK when MachinesAvailablePage is 0 and zero machines have been confirmed" in {

      val answers =
        completeUserAnswersWithData.set(MachinesAvailablePage, 0L).success.value.set(ConfirmNumberOfMachinesInterrupterPage, true).success.value
      val application = applicationBuilder(userAnswers = Some(answers)).build()

      running(application) {
        val request = FakeRequest(GET, routes.DeclareAndSubmitController.onPageLoad().url)
        val result = route(application, request).value

        status(result) mustEqual OK
      }
    }

    "must redirect to SystemErrorController when the submission call fails" in {

      val mockSessionRepository = mock[SessionRepository]

      val mockService = mock[GamblingService]
      when(mockService.submitReturn(any[String], any[SubmitReturnRequest])(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("upstream error")))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithData))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[GamblingService].toInstance(mockService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, declareAndSubmitRoute).withSession("sessionId" -> "session-id-value")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.SystemErrorController.onPageLoad().url
      }
    }

    "must redirect to SelectReturnController on a GET when no SelectedReturn is found in the session" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, declareAndSubmitRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.SelectReturnController.onPageLoad().url
      }
    }

    "must redirect to Check Your Answers for a GET when MachinesAvailablePage is 0" in {

      val answers = completeUserAnswersWithData.set(MachinesAvailablePage, 0L).success.value
      val application = applicationBuilder(userAnswers = Some(answers)).build()
      running(application) {
        val request = FakeRequest(GET, declareAndSubmitRoute)
        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.CheckYourAnswersController.onPageLoad().url
      }
    }

    "must redirect to SelectReturnController on a POST when no SelectedReturn is found in the session" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, declareAndSubmitRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.SelectReturnController.onPageLoad().url
      }
    }
  }
}
