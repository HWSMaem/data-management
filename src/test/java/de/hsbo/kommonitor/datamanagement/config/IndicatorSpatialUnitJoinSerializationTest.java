package de.hsbo.kommonitor.datamanagement.config;

import de.hsbo.kommonitor.datamanagement.model.IndicatorSpatialUnitJoinItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class IndicatorSpatialUnitJoinSerializationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
            .withUserConfiguration(JacksonConfig.class, ProductionMapperConfiguration.class);

    @Test
    void unmarkedJoinKeepsItsExactLegacyJsonContract() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            var mapper = context.getBean(JsonMapper.class);
            var json = mapper.valueToTree(new IndicatorSpatialUnitJoinItem("spatial-unit", "Spatial unit"));
            assertThat(json).as("Unmarked join JSON must omit both absent r7 properties")
                    .isEqualTo(mapper.readTree("""
                            {"permissions":[],"ownerId":null,"spatialUnitId":"spatial-unit",
                             "spatialUnitName":"Spatial unit","userPermissions":[],"isPublic":null}
                            """));
        });
    }

    @Test
    void unrelatedLegacyNullPropertiesRemainPresent() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            var json = context.getBean(JsonMapper.class)
                    .valueToTree(new IndicatorSpatialUnitJoinItem("spatial-unit", "Spatial unit"));
            assertThat(json.has("ownerId")).isTrue();
            assertThat(json.get("ownerId").isNull()).isTrue();
            assertThat(json.has("isPublic")).isTrue();
            assertThat(json.get("isPublic").isNull()).isTrue();
        });
    }

    @ParameterizedTest
    @EnumSource(IndicatorSpatialUnitJoinItem.PrivateResultStateEnum.class)
    void markedJoinKeepsItsGenerationAndState(IndicatorSpatialUnitJoinItem.PrivateResultStateEnum state) {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            var join = new IndicatorSpatialUnitJoinItem("spatial-unit", "Spatial unit")
                    .privateResultGeneration(7L).privateResultState(state);
            var json = context.getBean(JsonMapper.class).valueToTree(join);
            assertThat(json.get("privateResultGeneration").asLong()).isEqualTo(7L);
            assertThat(json.get("privateResultState").asString()).isEqualTo(state.getValue());
            assertThat(json.has("ownerId")).isTrue();
            assertThat(json.get("ownerId").isNull()).isTrue();
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class ProductionMapperConfiguration {
        @Bean
        JsonMapper productionMapper(JsonMapper.Builder builder) {
            return new HttpConfig().provideObjectMapper(builder);
        }
    }
}
