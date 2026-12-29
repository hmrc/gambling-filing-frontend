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

package models.requests

import models.{Regime, SelectedReturn, UserAnswers}
import pages.SelectReturnPage
import play.api.mvc.{Request, WrappedRequest}

/** Common part of OptionalDataRequest and DataRequest. FormWithCSRFAndTabCheck adds "regNum" and "consecNo" of the "selectedReturn" to the form as
  * hidden fields then "TabCheckAction" checks them on submit.
  */
sealed trait ReturnRequest {
  def regNum: String
  def selectedReturn: Option[SelectedReturn]
}

case class OptionalDataRequest[A](request: Request[A], regNum: String, regime: Regime, userAnswers: Option[UserAnswers])
    extends WrappedRequest[A](request)
    with ReturnRequest {
  def selectedReturn: Option[SelectedReturn] = userAnswers.flatMap(_.get(SelectReturnPage))
}

case class DataRequest[A](request: Request[A], regNum: String, regime: Regime, userAnswers: UserAnswers)
    extends WrappedRequest[A](request)
    with ReturnRequest {
  def selectedReturn: Option[SelectedReturn] = userAnswers.get(SelectReturnPage)
}
