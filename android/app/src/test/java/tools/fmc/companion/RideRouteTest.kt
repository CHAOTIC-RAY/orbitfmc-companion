package tools.fmc.companion

import kotlin.test.*

class RideRouteTest {
    private val end=RidePlace("Test",Geo(4.001,73.001))
    private val fixture="""{"code":"Ok","routes":[{"duration":60,"legs":[{"steps":[
        {"name":"A","maneuver":{"type":"depart"},"geometry":{"coordinates":[[73.0,4.0],[73.0,4.001]]}},
        {"name":"B","maneuver":{"type":"turn","modifier":"right"},"geometry":{"coordinates":[[73.0,4.001],[73.001,4.001]]}},
        {"name":"","maneuver":{"type":"arrive"},"geometry":{"coordinates":[[73.001,4.001],[73.001,4.001]]}}
    ]}]}]}"""
    @Test fun geoInput(){
        assertEquals(end.pt,coordinates("4.001, 73.001"))
        assertNull(coordinates("-95,32"))
        assertNull(coordinates("NaN,1"))
        assertNull(coordinates("1,2,3"))
    }
    @Test fun progressAndWatchDirection(){
        val road=parseRoad(fixture,"car",end)
        assertEquals(3,road.points.size)
        val a=road.locate(Geo(4.0002,73.0),0)
        assertEquals(6,a.cue.turn)
        assertTrue(a.cue.meters in 87..91)
        assertTrue(a.cue.label.contains("onto B"))
        val b=road.locate(Geo(4.001,73.0004),a.idx)
        assertEquals(13,b.cue.turn)
        assertTrue(b.remaining<a.remaining)
        assertTrue(road.locate(end.pt,b.idx).remaining<1)
        assertTrue(road.locate(Geo(4.002,73.0),0).offset>65)
    }
    @Test fun rejectMissingRoutes(){assertFails{parseRoad("""{"code":"NoRoute"}""","car",end)}}
}
