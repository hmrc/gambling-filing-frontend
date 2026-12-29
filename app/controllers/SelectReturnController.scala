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

import controllers.SelectReturnController.SortBy
import controllers.actions.{AuthenticatedAction, AuthorisedAction, DataRetrievalAction, GRNValidator, ValidateAction}
import models.{NormalMode, Regime, SelectedReturn, UserAnswers}
import models.requests.OptionalDataRequest
import pages.OpenReturnPeriodsPage
import play.api.mvc.Results.Redirect
import play.api.mvc.{Action, ActionFilter, AnyContent, MessagesControllerComponents, Result}
import repositories.SessionRepository
import services.GamblingService
import utils.DateTimeFormats
import utils.QueryParameters.OrderBy
import views.html.SelectReturnView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class SelectReturnController @Inject() (
  val controllerComponents: MessagesControllerComponents,
  authenticate: AuthenticatedAction,
  authorise: AuthorisedAction,
  validate: ValidateAction,
  getData: DataRetrievalAction,
  sessionRepository: SessionRepository,
  gamblingService: GamblingService,
  openReturnsView: SelectReturnView
)(implicit ec: ExecutionContext)
    extends BaseFilingController {

  def landing(mgdRegNumber: String): Action[AnyContent] =
    authenticate { implicit request =>
      val regNum = mgdRegNumber.toUpperCase().trim
      if (GRNValidator.validateRegNum(Regime.MGD, regNum)) {
        Redirect(routes.SelectReturnController.onPageLoad()).addingToSession("regNum" -> regNum)
      } else {
        logger.warn(s"invalid mgdRegNumber, redirecting to access denied")
        Redirect(controllers.routes.AccessDeniedController.onPageLoad())
      }
    }

  def onPageLoad(): Action[AnyContent] =
    (authorise andThen validate andThen getData).async { implicit request =>
      val regNum = request.regNum
      val logTxt = s"for regNum=$regNum"

      gamblingService
        .getOpenReturnPeriods(request.regime.code, regNum, SortBy.DueDate, OrderBy.Descending)
        .flatMap { openReturnPeriods =>
          val userAnswers = request.userAnswers.getOrElse(UserAnswers(request.regNum))
          Future
            .fromTry(userAnswers.set(OpenReturnPeriodsPage, openReturnPeriods))
            .flatMap(sessionRepository.set)
            .map(_ =>
              Ok(
                openReturnsView(regNum, openReturnPeriods)
              )
            )
        }
        .recover { case ex =>
          logger.error(s"$logTxt CALL to gamblingService.getOpenReturnPeriods FAILED", ex)
          Redirect(controllers.routes.SystemErrorController.onPageLoad())
        }
    }

  def selectOpenPeriod(mgdRegNumber: String, consecNo: Int): Action[AnyContent] =
    (authorise andThen validate andThen getData andThen sameClient(mgdRegNumber)).async { implicit request =>
      request.userAnswers
        .flatMap(_.get(OpenReturnPeriodsPage))
        .flatMap(_.openPeriods.find(_.consecNo == consecNo))
        .flatMap(openPeriod => DateTimeFormats.parseMgdPeriod(openPeriod.period))
        .fold(Future.successful(Redirect(routes.SelectReturnController.onPageLoad()))) { (periodStart, periodEnd) =>
          val userAnswers = request.userAnswers.getOrElse(UserAnswers(request.regNum))
          Future
            .fromTry(userAnswers.selectPeriod(SelectedReturn(consecNo, periodStart, periodEnd)))
            .flatMap(sessionRepository.set)
            .map(_ => Redirect(routes.IntroductionController.onPageLoad()))
        }
    }

  private def sameClient(mgdRegNumber: String): ActionFilter[OptionalDataRequest] =
    new ActionFilter[OptionalDataRequest] {
      override protected def executionContext: ExecutionContext = ec

      override protected def filter[A](request: OptionalDataRequest[A]): Future[Option[Result]] =
        if (mgdRegNumber != request.regNum) {
          logger.warn("Client or return was changed in another tab, redirecting to access denied")
          Future.successful(Some(Redirect(routes.AccessDeniedController.onPageLoad())))
        } else {
          Future.successful(None)
        }
    }
}

private object SelectReturnController {
  object SortBy {
    val Period = 1
    val DueDate = 2
    val Status = 3
  }
}
