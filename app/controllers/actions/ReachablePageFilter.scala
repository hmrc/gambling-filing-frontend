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

import controllers.routes
import models.{CheckMode, Mode, NormalMode}
import models.requests.OptionalDataRequest
import navigation.CheckYourAnswersValidator
import pages.{CheckYourAnswersReachedPage, NegativeDutyBroughtForwardInputPage, NegativeDutyPage, Page}
import play.api.mvc.Results.Redirect
import play.api.mvc.{ActionFilter, Call, Result}

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ReachablePageFilter @Inject() (implicit ec: ExecutionContext) {

  // Last questions before CYA, the CYA Back link opens them in NormalMode
  private val lastPages: Set[Page] = Set(NegativeDutyPage, NegativeDutyBroughtForwardInputPage)

  /** Guards a question page so users stay in the journey they are in. Uses the CYA (Check Your Answers) reached flag to distinguish between the
    * first-time journey and the CYA change loop:
    *   - NormalMode after CYA reached: redirect to the same question in CheckMode, or to CYA if the question does not apply. The last questions
    *     before CYA are allowed, so the CYA Back link can open them.
    *   - CheckMode before CYA reached: redirect to the first unanswered question in NormalMode, or to CYA if all answered.
    *   - CheckMode for a question that does not apply to the current answers: redirect to CYA.
    *   - otherwise the request continues.
    *
    * @param page
    *   The page being guarded.
    * @param mode
    *   Mode from the requested URL.
    * @param pageRoute
    *   Route of the guarded page, used to build its CheckMode URL.
    * @return
    *   None to let the request proceed otherwise a Redirect to the route the user should be on.
    */
  def apply(page: Page, mode: Mode, pageRoute: Mode => Call): ActionFilter[OptionalDataRequest] =
    new ActionFilter[OptionalDataRequest] {
      override protected def executionContext: ExecutionContext = ec

      override protected def filter[A](request: OptionalDataRequest[A]): Future[Option[Result]] =
        Future.successful(
          request.userAnswers.flatMap { ua =>
            val cyaReached = ua.get(CheckYourAnswersReachedPage).contains(true)
            mode match {
              case NormalMode if cyaReached && lastPages.contains(page) && CheckYourAnswersValidator.isReachable(page)(ua) =>
                None
              case NormalMode if cyaReached && CheckYourAnswersValidator.isReachable(page)(ua) =>
                Some(Redirect(pageRoute(CheckMode)))
              case NormalMode if cyaReached =>
                Some(Redirect(routes.CheckYourAnswersController.onPageLoad()))
              case CheckMode if !cyaReached =>
                Some(
                  Redirect(CheckYourAnswersValidator.checkForMissingAnswers(ua, NormalMode).getOrElse(routes.CheckYourAnswersController.onPageLoad()))
                )
              case CheckMode if !CheckYourAnswersValidator.isReachable(page)(ua) =>
                Some(Redirect(routes.CheckYourAnswersController.onPageLoad()))
              case _ =>
                None
            }
          }
        )
    }
}
