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

import controllers.actions.*
import forms.MgdLowerRateFormProvider
import models.{Mode, UserAnswers}
import navigation.Navigator
import pages.{MgdLowerRatePage, NetTakingsLowerPage, SelectReturnPage}
import play.api.i18n.MessagesApi
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import views.html.MgdLowerRateView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class MgdLowerRateController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  authorise: AuthorisedAction,
  validate: ValidateAction,
  getData: DataRetrievalAction,
  tabCheck: TabCheckAction,
  journeyComplete: JourneyCompleteAction,
  reachable: ReachablePageFilter,
  formProvider: MgdLowerRateFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: MgdLowerRateView
)(implicit ec: ExecutionContext)
    extends BaseFilingController {

  def onPageLoad(mode: Mode): Action[AnyContent] =
    (authorise andThen validate andThen getData andThen journeyComplete andThen reachable(MgdLowerRatePage,
                                                                                          mode,
                                                                                          routes.MgdLowerRateController.onPageLoad
                                                                                         )).async { implicit request =>
      request.userAnswers.flatMap(_.get(SelectReturnPage)) match {
        case None =>
          logger.info(s" no selectedReturn found for regNum=${request.regNum}")
          Future.successful(Redirect(controllers.routes.SelectReturnController.onPageLoad()))

        case Some(selectedReturn) =>
          val netTakings = request.userAnswers.flatMap(_.get(NetTakingsLowerPage))
          val form = formProvider(netTakings)
          val preparedForm = request.userAnswers.flatMap(_.get(MgdLowerRatePage)).fold(form)(form.fill)

          Future.successful(Ok(view(preparedForm, mode, selectedReturn)))
      }
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (authorise andThen getData andThen tabCheck andThen journeyComplete andThen reachable(MgdLowerRatePage,
                                                                                          mode,
                                                                                          routes.MgdLowerRateController.onPageLoad
                                                                                         )).async { implicit request =>
      request.userAnswers match {
        case None => Future.successful(Redirect(controllers.routes.JourneyRecoveryController.onPageLoad()))
        case Some(userAnswers) =>
          userAnswers.get(SelectReturnPage) match {
            case None =>
              logger.info(s" no selectedReturn found for regNum=${request.regNum}")
              Future.successful(Redirect(controllers.routes.SelectReturnController.onPageLoad()))

            case Some(selectedReturn) =>
              val netTakings = userAnswers.get(NetTakingsLowerPage)
              formProvider(netTakings)
                .bindFromRequest()
                .fold(
                  formWithErrors => Future.successful(BadRequest(view(formWithErrors, mode, selectedReturn))),
                  value =>
                    for {
                      updatedAnswers <- Future.fromTry(userAnswers.set(MgdLowerRatePage, value))
                      _              <- sessionRepository.set(updatedAnswers)
                    } yield Redirect(
                      navigator.nextPage(MgdLowerRatePage, mode, updatedAnswers)
                    )
                )
          }
      }
    }
}
