package cgeo.geocaching.projectgc;

import cgeo.geocaching.utils.JsonUtils;

import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

/** fork-only, see branch feat/pgc-metadata */
public class PgcMetadataTest {

    @Test
    public void parseAnswer() throws Exception {
        final PgcMetadata.Data data = PgcMetadata.parse(JsonUtils.mapper.readTree(
                "{\"elevation\":87,\"region\":\"Skåne\",\"county\":\"Höör\",\"isChallenge\":true,\"favoritePointsWilson\":17.6}"));
        assertThat(data.region).isEqualTo("Skåne");
        assertThat(data.county).isEqualTo("Höör");
        assertThat(data.elevation).isEqualTo(87);
        assertThat(data.wilson).isEqualTo(17.6f);
        assertThat(data.location()).isEqualTo("Skåne, Höör");
    }

    @Test
    public void parseNulls() throws Exception {
        final PgcMetadata.Data data = PgcMetadata.parse(JsonUtils.mapper.readTree(
                "{\"elevation\":null,\"region\":null,\"county\":\"Höör\",\"isChallenge\":false,\"favoritePointsWilson\":null}"));
        assertThat(data.region).isNull();
        assertThat(data.elevation).isNull();
        assertThat(data.wilson).isNull();
        assertThat(data.location()).isEqualTo("Höör");
        assertThat(PgcMetadata.parse(JsonUtils.mapper.readTree("{\"region\":\"\",\"county\":\" \"}")).location()).isNull();
    }

    @Test
    public void regionEnd() {
        assertThat(PgcMetadataRows.regionEnd("Skåne, Sweden")).isEqualTo(5);
        assertThat(PgcMetadataRows.regionEnd("Sweden")).isEqualTo(-1);
    }

    @Test
    public void path() {
        assertThat(ProjectGcApi.pgcMetadataPath("GCA5DKG")).isEqualTo("/api/v1/geocache/pgc-metadata/gccode:GCA5DKG");
    }
}
