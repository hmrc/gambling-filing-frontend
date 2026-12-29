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

package base

import com.typesafe.config.ConfigFactory
import config.FrontendAppConfig
import controllers.actions.*
import models.requests.OptionalDataRequest
import models.{Regime, SelectedReturn, UserAnswers}
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import org.scalamock.scalatest.MockFactory
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatest.{OptionValues, TryValues}
import pages.SelectReturnPage
import play.api.i18n.{Messages, MessagesApi}
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.mvc.Request
import play.api.test.FakeRequest
import play.api.{Application, Configuration}

import java.time.LocalDate

trait SpecBase extends AnyFreeSpec with Matchers with TryValues with OptionValues with ScalaFutures with IntegrationPatience with MockFactory {

  implicit val actorSystem: ActorSystem = ActorSystem("unit-tests")
  implicit val mat: Materializer = Materializer.createMaterializer(actorSystem)

  val userAnswersId: String = "id"

  def emptyUserAnswers: UserAnswers = UserAnswers(userAnswersId)

  def messages(app: Application): Messages = app.injector.instanceOf[MessagesApi].preferred(FakeRequest())

  private def answersWithReturn: UserAnswers =
    emptyUserAnswers.set(SelectReturnPage, SelectedReturn(1, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 3, 31))).success.value

  /** Request as the controllers pass it to the views, regNum is the same as in {@see FakeAuthorisedAction} */
  def withData[A](request: Request[A], userAnswers: UserAnswers = answersWithReturn): OptionalDataRequest[A] =
    OptionalDataRequest(request, "XGM00003122200", Regime.MGD, Some(userAnswers))

  protected def applicationBuilder(userAnswers: Option[UserAnswers] = None, regime: Regime = Regime.MGD): GuiceApplicationBuilder =
    new GuiceApplicationBuilder()
      .overrides(
        bind[DataRequiredAction].to[DataRequiredActionImpl],
        bind[AuthenticatedAction].toInstance(new FakeAuthenticatedAction(play.api.mvc.PlayBodyParsers()(mat))),
        bind[AuthorisedAction].toInstance(new FakeAuthorisedAction(play.api.mvc.PlayBodyParsers()(mat), regime)),
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers))
      )

  protected val testFrontendAppConfig = new FrontendAppConfig(
    Configuration(ConfigFactory.parseString("""
                                              |mongodb {
                                              |  uri = "mongodb://localhost:27017/gambling-filing-frontend-test"
                                              |  timeToLiveInSeconds = 900
                                              |}
                                              |
                                              |microservice {
                                              |  services {
                                              |    gambling-management-frontend {
                                              |      protocol = http
                                              |      host = localhost
                                              |      port = 10400
                                              |    }
                                              |
                                              |    feedback-frontend {
                                              |      protocol = http
                                              |      host = localhost
                                              |      port = 9514
                                              |    }
                                              |  }
                                              |}
                                              |
                                              |host = "http://localhost:9000"
                                              |
                                              |urls {
                                              |  login = "http://foo.com/login"
                                              |  loginContinue = "http://foo.com/bar"
                                              |  signOut = "http://foo.com/sign-out"
                                              |  hmrcOnlineServiceDesk = "http://foo.com/help"
                                              |}
                                              |
                                              |contact-frontend {
                                              |  host = "http://localhost:9250"
                                              |}
                                              |
                                              |timeout-dialog {
                                              |  timeout = 10
                                              |  countdown = 5
                                              |}
                                              |
                                              |mgd {
                                              | lower-rate-duty-percentage = 0.05
                                              | standard-rate-duty-percentage = 0.2
                                              | higher-rate-duty-percentage = 0.25
                                              | under-declared-duty-minimum-limit = 10000
                                              | under-declared-duty-maximum-limit = 50000
                                              | under-declared-duty-percentage = 0.01
                                              |}
                                              |features {
                                              |  welsh-translation = false
                                              |}
                                              |""".stripMargin))
  )

}
