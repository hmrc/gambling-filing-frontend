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
import controllers.routes
import models.requests.OptionalDataRequest
import models.{CheckMode, NormalMode, Regime, SelectedReturn, UserAnswers}
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify}
import org.scalatestplus.mockito.MockitoSugar
import pages.*
import play.api.inject.bind
import play.api.mvc.{Request, Result}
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

  private val regNum = "XGM00003122200"
  private val otherRegNum = "XWM00003102200"

  private val selectedReturn = SelectedReturn(1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31))

  private val userAnswers: UserAnswers = emptyUserAnswers.set(SelectReturnPage, selectedReturn).success.value

  private val allYes: UserAnswers =
    Seq(NetTakingsLowerRatePage,
        NetTakingsStandardRatePage,
        NetTakingsHigherRatePage,
        UnderDeclaredDutyPage,
        UnderDeclaredDutyLimitsPage,
        NegativeDutyPage
       )
      .foldLeft(userAnswers)((ua, p) => ua.set(p, true).success.value)
      .set(MachinesAvailablePage, 10L)
      .success
      .value
      .set(NetTakingsLowerPage, BigDecimal(2000))
      .success
      .value
      .set(NetTakingsStandardPage, BigDecimal(2000))
      .success
      .value
      .set(NetTakingsHigherPage, BigDecimal(2000))
      .success
      .value
      .set(MgdLowerRatePage, BigDecimal(100))
      .success
      .value
      .set(MgdStandardRatePage, BigDecimal(100))
      .success
      .value
      .set(MgdHigherRatePage, BigDecimal(100))
      .success
      .value
      .set(UnderDeclaredDutyReasonableCarePage, false)
      .success
      .value
      .set(TotalUnderDeclaredDutyPage, BigDecimal(100))
      .success
      .value
      .set(NegativeDutyBroughtForwardInputPage, BigDecimal(-1))
      .success
      .value

  private def questionUrls = Seq(
    routes.MachinesAvailableController.onPageLoad,
    routes.NetTakingsLowerRateController.onPageLoad,
    routes.NetTakingsLowerController.onPageLoad,
    routes.MgdLowerRateController.onPageLoad,
    routes.NetTakingsStandardRateController.onPageLoad,
    routes.NetTakingsStandardController.onPageLoad,
    routes.MgdStandardRateController.onPageLoad,
    routes.NetTakingsHigherRateController.onPageLoad,
    routes.NetTakingsHigherController.onPageLoad,
    routes.MgdHigherRateController.onPageLoad,
    routes.UnderDeclaredDutyController.onPageLoad,
    routes.UnderDeclaredDutyReasonableCareController.onPageLoad,
    routes.UnderDeclaredDutyLimitsController.onPageLoad,
    routes.TotalUnderDeclaredDutyController.onPageLoad,
    routes.NegativeDutyController.onPageLoad,
    routes.NegativeDutyBroughtForwardInputController.onPageLoad
  )

  private def otherUrls = Seq(
    routes.IntroductionController.onPageLoad(),
    routes.CheckYourAnswersController.onPageLoad(),
    routes.ConfirmNumberOfMachinesInterrupterController.onPageLoad(),
    routes.DeclareAndSubmitController.onPageLoad()
  ).map(_.url)

  private def normalUrls = questionUrls.map(_(NormalMode).url) ++ otherUrls

  private def changeUrls = questionUrls.map(_(CheckMode).url)

  private def formRequest(tabRegNum: String, tabConsecNo: String): Request[?] =
    FakeRequest(POST, "/").withFormUrlEncodedBody("tabRegNum" -> tabRegNum, "tabConsecNo" -> tabConsecNo)

  "Tab Check Action" - {

    "must continue when the form was opened for the current client and return" in {

      val request = OptionalDataRequest(formRequest(regNum, "1"), regNum, Regime.MGD, Some(userAnswers))

      new Harness().callFilter(request).futureValue mustBe None
    }

    "must redirect to access denied when the form was opened for a different client" in {

      val request = OptionalDataRequest(formRequest(otherRegNum, "1"), regNum, Regime.MGD, Some(userAnswers))

      val result = new Harness().callFilter(request).map(_.value)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual routes.AccessDeniedController.onPageLoad().url
    }

    "must redirect to access denied when the form was opened for a different client and there is no data in the cache" in {

      val request = OptionalDataRequest(formRequest(otherRegNum, "1"), regNum, Regime.MGD, None)

      val result = new Harness().callFilter(request).map(_.value)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual routes.AccessDeniedController.onPageLoad().url
    }

    "must redirect to access denied when the form was opened for a different return" in {

      val request = OptionalDataRequest(formRequest(regNum, "2"), regNum, Regime.MGD, Some(userAnswers))

      val result = new Harness().callFilter(request).map(_.value)

      status(result) mustEqual SEE_OTHER
      redirectLocation(result).value mustEqual routes.AccessDeniedController.onPageLoad().url
    }

    "must continue for the same client when no return is selected" in {

      val request = OptionalDataRequest(formRequest(regNum, "1"), regNum, Regime.MGD, None)

      new Harness().callFilter(request).futureValue mustBe None
    }

    "must add the client and return to the form on every page" in {

      val application = applicationBuilder(userAnswers = Some(allYes)).build()
      val changeApplication = applicationBuilder(userAnswers = Some(allYes.set(CheckYourAnswersReachedPage, true).success.value)).build()

      Seq(application -> normalUrls, changeApplication -> changeUrls).foreach { (app, urls) =>
        running(app) {
          urls.foreach { url =>
            val result = route(app, FakeRequest(GET, url)).value
            withClue(s"GET $url: ") {
              status(result) mustEqual OK
              val form = Jsoup.parse(contentAsString(result)).select("form[method=POST]")
              form.select("input[name=tabRegNum]").attr("value") mustEqual regNum
              form.select("input[name=tabConsecNo]").attr("value") mustEqual "1"
            }
          }
        }
      }
    }

    "must not save anything on any page when the client was changed in another tab" in {

      val mockSessionRepository = mock[SessionRepository]
      val application =
        applicationBuilder(userAnswers = Some(allYes)).overrides(bind[SessionRepository].toInstance(mockSessionRepository)).build()

      running(application) {
        (normalUrls ++ changeUrls).foreach { url =>
          val request = FakeRequest(POST, url).withFormUrlEncodedBody("value" -> "5", "tabRegNum" -> otherRegNum, "tabConsecNo" -> "1")
          val result = route(application, request).value
          withClue(s"POST $url: ") {
            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual routes.AccessDeniedController.onPageLoad().url
          }
        }
        verify(mockSessionRepository, never()).set(any[UserAnswers])
      }
    }
  }
}
