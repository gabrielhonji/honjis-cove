package com.coveninja.cove.ui.pages.home
import com.coveninja.cove.shared.data.*
import com.coveninja.cove.shared.fixture.FixtureAppGraph
import com.coveninja.cove.shared.model.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.*
@OptIn(ExperimentalCoroutinesApi::class)
class HomeControllerLoadingTest {
 @Test fun `same library does not recalculate and error remains distinguishable from empty`()=runTest {
  var calls=0;var fail=false
  val discovery=object:DiscoveryRepository by UnavailableDiscoveryRepository {
   override suspend fun recommended(type:MediaType,limit:Int):List<Media> {calls++;if(fail)error("Synthetic failure");return emptyList()}
  }
  val controller=HomeController(FixtureAppGraph().content,discovery,UnavailableAddonRepository,backgroundScope)
  controller.refreshPersonal(HomeLayout.Default,1);runCurrent()
  assertEquals("empty",controller.personalOutcome);assertEquals(1,calls)
  controller.refreshPersonal(HomeLayout.Default,1);runCurrent();assertEquals(1,calls)
  fail=true;controller.refreshPersonal(HomeLayout.Default,2);runCurrent();assertEquals("error",controller.personalOutcome)
  fail=false;controller.refreshPersonal(HomeLayout.Default);runCurrent();assertEquals("empty",controller.personalOutcome)
 }
}
