package team.korscripterdev.mineofduty.engine.texture;

/** Layers of the material texture arrays. Each is generated procedurally by {@link ProceduralTextures}. */
public enum TextureLayer {
	PLAIN, ASPHALT, CONCRETE, BRICK, GRASS, DIRT, ROCK, BARK, LEAVES, METAL_RUST, FACADE, TILE, WOOD, MOSS, SAND,
	PAINTED_METAL, FABRIC, FLESH, PLASTER, GRAVEL, IVY, ROOF, SKIN, HAIR, SNOW, GRASS_BLADES, ROAD_LINES, SCREEN;

	public static TextureLayer parse(String s) {
		try {
			return valueOf(s.toUpperCase(java.util.Locale.ROOT));
		} catch (IllegalArgumentException | NullPointerException e) {
			return PLAIN;
		}
	}
}
