package nl.lexemmens.podman;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.testing.MojoRule;
import org.apache.maven.project.MavenProject;
import org.junit.Rule;
import org.junit.Test;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class BuildMojoConfigurationTest {

    @Rule
    public MojoRule rule = new MojoRule();

    @Test
    public void testMavenInjectsOptionsAndUserProperty() throws Exception {
        MavenProject project = rule.readMavenProject(new File("src/test/resources/build-options"));
        MavenSession session = rule.newMavenSession(project);
        session.getUserProperties().setProperty("podman.additionalBuildOpts", "--secret=id=token,env=TOKEN");

        BuildMojo mojo = (BuildMojo) rule.lookupConfiguredMojo(session, rule.newMojoExecution("build"));
        assertEquals("--secret=id=token,env=TOKEN", mojo.additionalBuildOpts);
        assertEquals(Arrays.asList("--label", "description=example image"), mojo.images.get(0).getBuild().getOptions());
        assertEquals(Collections.singletonList("--network=host"), mojo.batch.getBuild().getOptions());
    }
}
