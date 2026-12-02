package team.korscripterdev.mineofduty.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapDocumentTest {
	private static final Set<String> PROPS = Set.of("crate", "car_0");

	private static MapDocument sample() {
		MapDocument d = new MapDocument();
		d.name = "테스트 맵";
		d.weather = "RAIN";
		d.timeOfDay = 20.5f;
		d.objects.add(new MapDocument.Placement("crate", 1, 2, 3, 0.5f, 1.5f));
		d.markers.add(new MapDocument.Marker("spawn", 0, 1, 0, 0));
		d.markers.add(new MapDocument.Marker("runner", 5, 1, 5, 1));
		return d;
	}

	@Test
	void roundTrip() throws IOException {
		MapDocument back = MapDocument.fromJson(sample().toJson(), PROPS::contains);
		assertEquals("테스트 맵", back.name);
		assertEquals("RAIN", back.weather);
		assertEquals(1, back.objects.size());
		assertEquals(1.5f, back.objects.get(0).scale());
		assertEquals("spawn", back.spawn().type());
	}

	private static void rejects(String mutation, java.util.function.Consumer<JsonObject> m) {
		JsonObject o = sample().toJson();
		m.accept(o);
		assertThrows(IOException.class, () -> MapDocument.fromJson(o, PROPS::contains), mutation);
	}

	@Test
	void rejectsInvalidContent() {
		rejects("format", o -> o.addProperty("format", "something-else"));
		rejects("future version", o -> o.addProperty("version", 99));
		rejects("unknown prop", o -> o.getAsJsonArray("objects").get(0).getAsJsonObject().addProperty("prop", "../../evil"));
		rejects("scale", o -> o.getAsJsonArray("objects").get(0).getAsJsonObject().addProperty("scale", 1000));
		rejects("NaN coordinate", o -> o.getAsJsonArray("objects").get(0).getAsJsonObject().addProperty("x", "NaN"));
		rejects("far coordinate", o -> o.getAsJsonArray("markers").get(1).getAsJsonObject().addProperty("z", 1e7));
		rejects("unknown marker", o -> o.getAsJsonArray("markers").get(1).getAsJsonObject().addProperty("type", "dragon"));
		rejects("weather", o -> o.addProperty("weather", "LAVA"));
		rejects("time", o -> o.addProperty("timeOfDay", 30));
		rejects("two spawns", o -> o.getAsJsonArray("markers").add(JsonParser.parseString("{\"type\":\"spawn\",\"x\":1,\"y\":1,\"z\":1}")));
		rejects("control chars", o -> o.addProperty("name", "bad\u0007name"));
	}

	@Test
	void storeSavesListsAndDeletes(@TempDir Path dir) throws IOException {
		MapStore store = new MapStore(dir, PROPS::contains);
		String id = store.freeId("My Map");
		assertEquals("My_Map", id);
		store.save(id, sample());
		assertEquals("My_Map_2", store.freeId("My Map"));
		assertEquals(1, store.list().size());
		assertTrue(store.list().get(0).valid());
		Files.writeString(dir.resolve("broken" + MapStore.EXT), "{not json");
		assertEquals(2, store.list().size());
		assertFalse(store.list().stream().filter(e -> e.id().equals("broken")).findFirst().orElseThrow().valid());
		store.delete(id);
		assertFalse(store.exists(id));
		assertThrows(IllegalArgumentException.class, () -> store.load("../outside"));
	}
}
