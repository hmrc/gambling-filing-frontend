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
import models.requests.OptionalDataRequest
import play.api.Logging
import play.api.mvc.Results.Redirect
import play.api.mvc.{ActionFilter, ActionFunction, AnyContent, Result}

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

/** Stops a form opened in old tab from being saved. All tabs share the same session, so the client or return can be changed in another tab. The form
  * has the client and return it was opened for as hidden fields {@see FormWithCSRFAndTabCheck} .
  */
class TabCheckActionImpl @Inject() (implicit val executionContext: ExecutionContext) extends TabCheckAction with Logging {

  override protected def filter[A](request: OptionalDataRequest[A]): Future[Option[Result]] = {
    val clientChanged = formValue(request, TabCheckAction.regNumField).exists(_ != request.regNum)
    val returnChanged = request.selectedReturn.exists { selectedReturn =>
      formValue(request, TabCheckAction.consecNoField).exists(_ != selectedReturn.consecNo.toString)
    }

    if (clientChanged || returnChanged) {
      logger.warn(s"Client or return was changed in another tab for ${request.path}")
      Future.successful(Some(Redirect(routes.AccessDeniedController.onPageLoad())))
    } else {
      Future.successful(None)
    }
  }

  private def formValue[A](request: OptionalDataRequest[A], field: String): Option[String] =
    request.body match {
      case body: AnyContent => body.asFormUrlEncoded.flatMap(_.get(field)).flatMap(_.headOption)
      case _                => None
    }
}

/** Used in onSubmit of all pages with a form */
trait TabCheckAction extends ActionFilter[OptionalDataRequest]

object TabCheckAction {
  val regNumField = "tabRegNum"
  val consecNoField = "tabConsecNo"
}

/** TabCheckAction and then JourneyCompleteAction, used in onSubmit instead of journeyComplete */
class JourneyTabCheckAction @Inject() (tabCheck: TabCheckAction, journeyComplete: JourneyCompleteAction)(implicit
                                                                                                         val executionContext: ExecutionContext
) extends ActionFunction[OptionalDataRequest, OptionalDataRequest] {

  override def invokeBlock[A](request: OptionalDataRequest[A], block: OptionalDataRequest[A] => Future[Result]): Future[Result] =
    tabCheck.andThen(journeyComplete).invokeBlock(request, block)
}
