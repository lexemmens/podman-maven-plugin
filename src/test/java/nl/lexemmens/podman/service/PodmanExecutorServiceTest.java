package nl.lexemmens.podman.service;

import nl.lexemmens.podman.config.image.single.SingleImageConfiguration;
import nl.lexemmens.podman.config.image.single.TestSingleImageConfigurationBuilder;
import nl.lexemmens.podman.config.podman.PodmanConfiguration;
import nl.lexemmens.podman.config.podman.TestPodmanConfigurationBuilder;
import nl.lexemmens.podman.enumeration.CGroupManager;
import nl.lexemmens.podman.enumeration.PullPolicy;
import nl.lexemmens.podman.executor.CommandExecutorDelegate;
import org.apache.commons.lang3.StringUtils;
import org.apache.maven.model.Build;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;
import org.junit.Before;
import org.junit.Test;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.junit.jupiter.MockitoExtension;
import org.zeroturnaround.exec.ProcessExecutor;

import java.io.File;
import java.util.*;

import static nl.lexemmens.podman.enumeration.ContainerFormat.DOCKER;
import static nl.lexemmens.podman.enumeration.ContainerFormat.OCI;
import static nl.lexemmens.podman.enumeration.TlsVerify.FALSE;
import static nl.lexemmens.podman.enumeration.TlsVerify.NOT_SPECIFIED;
import static nl.lexemmens.podman.enumeration.TlsVerify.TRUE;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@RunWith(MockitoJUnitRunner.class)
public class PodmanExecutorServiceTest {

    @Mock
    private MavenProject mavenProject;

    @Mock
    private Build build;

    @Mock
    private Log log;

    @Mock
    private CommandExecutorDelegate commandExecutorDelegate;

    private PodmanExecutorService podmanExecutorService;

    @Before
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testLogin() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(FALSE).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.login("registry.example.com", "username", "password");

        Assertions.assertEquals("podman login --tls-verify=false registry.example.com -u=username -p=password", delegate.getCommandAsString());
    }

    @Test
    public void testLoginWithTlsNotSpecified() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(NOT_SPECIFIED).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.login("registry.example.com", "username", "password");

        Assertions.assertEquals("podman login registry.example.com -u=username -p=password", delegate.getCommandAsString());
    }

    @Test
    public void testLoginWithoutTls() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.login("registry.example.com", "username", "password");

        Assertions.assertEquals("podman login registry.example.com -u=username -p=password", delegate.getCommandAsString());
    }

    @Test
    public void testLoginFailed() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(FALSE).initAndValidate(mavenProject, log).build();

        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, commandExecutorDelegate);

        when(commandExecutorDelegate.executeCommand(isA(ProcessExecutor.class))).thenThrow(new MojoExecutionException("Login failed"));

        Assertions.assertThrows(MojoExecutionException.class, () -> podmanExecutorService.login("registry.example.com", "username", "password"));
    }

    @Test
    public void testLoginPasswordObfuscatedUponFailure() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(FALSE).initAndValidate(mavenProject, log).build();

        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, commandExecutorDelegate);

        when(commandExecutorDelegate.executeCommand(isA(ProcessExecutor.class))).thenThrow(new MojoExecutionException("Command failed: podman login --tls-verify=false registry.example.com -u=username -p=password"));

        try {
            podmanExecutorService.login("registry.example.com", "username", "password");
            Assertions.fail("This should not happen");
        } catch (MojoExecutionException e) {
            Assertions.assertEquals("Command failed: podman login --tls-verify=false registry.example.com -u=username -p=**********", e.getMessage());
        }
    }

    @Test
    public void testLoginPasswordObfuscatedUponFailureWithComplexPassword() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(FALSE).initAndValidate(mavenProject, log).build();

        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, commandExecutorDelegate);

        when(commandExecutorDelegate.executeCommand(isA(ProcessExecutor.class))).thenThrow(new MojoExecutionException("Command failed: podman login --tls-verify=false registry.example.com -u=username -p=gX^@k0&)12s@"));

        try {
            podmanExecutorService.login("registry.example.com", "username", "gX^@k0&)12s@");
            Assertions.fail("This should not happen");
        } catch (MojoExecutionException e) {
            Assertions.assertEquals("Command failed: podman login --tls-verify=false registry.example.com -u=username -p=**********", e.getMessage());
        }
    }

    @Test
    public void testPush() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.push("registry.example.com/sample/1.0.0");

        Assertions.assertEquals("podman push --tls-verify=true registry.example.com/sample/1.0.0", delegate.getCommandAsString());
    }

    @Test
    public void testVersion() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.version();

        Assertions.assertEquals("podman version", delegate.getCommandAsString());
    }

    @Test
    public void testTag() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.tag("this_is_an_image_hash", "registry.example.com/sample/1.0.0");

        Assertions.assertEquals("podman tag this_is_an_image_hash registry.example.com/sample/1.0.0", delegate.getCommandAsString());
    }

    @Test
    public void testRemoveLocalImage() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.removeLocalImage("registry.example.com/sample/1.0.0");

        Assertions.assertEquals("podman rmi registry.example.com/sample/1.0.0", delegate.getCommandAsString());
    }

    @Test
    public void testSave() throws MojoExecutionException {
        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.save("image_arhive.tar.gz", "registry.example.com/sample/1.0.0");

        Assertions.assertEquals("podman save --format=oci-archive --output=image_arhive.tar.gz registry.example.com/sample/1.0.0", delegate.getCommandAsString());
    }

    @Test
    public void testBuildOciFormat() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false .",
                delegate.getCommandAsString());
    }

    @Test
    public void testBuildAdditionalOptions() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();
        image.getBuild().setOptions(Arrays.asList("--secret=id=user,env=USER", "--label", "description=two words"));
        image.getBuild().setUlimits(Collections.singletonMap("nofile", "1024"));

        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);
        podmanExecutorService.build(image, "--secret=id=token,env=TOKEN --label 'example=more words' --secret=id=file,src=/tmp/secret");

        Assertions.assertEquals(Arrays.asList(
                "podman", "build", "--tls-verify=true", "--format=oci",
                "--file=" + image.getBuild().getTargetContainerFile(), "--no-cache=false",
                "--ulimit=nofile=1024", "--secret=id=user,env=USER", "--label", "description=two words",
                "--secret=id=token,env=TOKEN", "--label", "example=more words",
                "--secret=id=file,src=/tmp/secret", "."), delegate.getCommand());
    }

    @Test
    public void testBuildRejectsUnmatchedQuotesWithoutExecuting() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, commandExecutorDelegate);

        MojoExecutionException exception = Assertions.assertThrows(MojoExecutionException.class,
                () -> podmanExecutorService.build(image, "--label 'unclosed"));
        Assertions.assertEquals("Unable to parse podman.additionalBuildOpts: check the quoting.", exception.getMessage());
        Mockito.verifyNoInteractions(commandExecutorDelegate);
    }

    @Test
    public void testBuildOciFormatWithCgroupFs() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .initAndValidate(mavenProject, log)
                .setCgroupManager(CGroupManager.CGROUPFS)
                .build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman --cgroup-manager=cgroupfs build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false .",
                delegate.getCommandAsString());
    }

    @Test
    public void testBuildOciFormatWithBuildArgs() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        Map<String, String> buildArgs = new HashMap<>();
        buildArgs.put("arg1", "value1");
        buildArgs.put("arg2", "value2");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .initAndValidate(mavenProject, log)
                .build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setBuildArgs(buildArgs)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false --build-arg=arg2=value2 --build-arg=arg1=value1 .",
                delegate.getCommandAsString());
    }

    @Test
    public void testBuildOciFormatWithBuildArgsViaSystemPropertiesAndConfiguration() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        System.setProperty("podman.buildArg.sysArg1", "sysArgValue1");

        Map<String, String> buildArgs = new HashMap<>();
        buildArgs.put("arg1", "value1");
        buildArgs.put("arg2", "value2");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .initAndValidate(mavenProject, log)
                .build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setBuildArgs(buildArgs)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false --build-arg=arg2=value2 --build-arg=arg1=value1 --build-arg=sysArg1=sysArgValue1 .",
                delegate.getCommandAsString());

        System.clearProperty("podman.buildArg.sysArg1");
    }

    @Test
    public void testBuildOciFormatWithBuildArgsViaSystemPropertiesOnly() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        System.setProperty("podman.buildArg.sysArg1", "sysArgValue1");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .initAndValidate(mavenProject, log)
                .build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false --build-arg=sysArg1=sysArgValue1 .",
                delegate.getCommandAsString());

        System.clearProperty("podman.buildArg.sysArg1");
    }

    @Test
    public void testBuildOciFormatWithBuildArgsOverrideViaSystemProperties() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        System.setProperty("podman.buildArg.arg1", "value3");

        Map<String, String> buildArgs = new HashMap<>();
        buildArgs.put("arg1", "value1");
        buildArgs.put("arg2", "value2");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .initAndValidate(mavenProject, log)
                .build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setBuildArgs(buildArgs)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false --build-arg=arg2=value2 --build-arg=arg1=value3 .",
                delegate.getCommandAsString());

        System.clearProperty("podman.buildArg.arg1");
    }

    @Test
    public void testBuildOciFormatWithSystemd() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .initAndValidate(mavenProject, log)
                .setCgroupManager(CGroupManager.SYSTEMD)
                .build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman --cgroup-manager=systemd build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false .",
                delegate.getCommandAsString());
    }

    @Test
    public void testBuildDockerFormat() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(DOCKER)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=docker --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false .",
                delegate.getCommandAsString());
    }


    @Test
    public void testBuildNoLayers() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(OCI)
                .setLayers(false)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file="
                + image.getBuild().getTargetContainerFile() + " --no-cache=false --layers=false .", delegate.getCommandAsString());
    }

    @Test
    public void testBuildPlatform() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(OCI)
                .setLayers(false)
                .setContainerfileDir("src/test/resources")
                .setPlatform("linux/arm64")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file="
                + image.getBuild().getTargetContainerFile() + " --no-cache=false --layers=false --platform=linux/arm64 .", delegate.getCommandAsString());

    }

    @Test
    public void testBuildPullPolicy() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(OCI)
                .setPullPolicy(PullPolicy.ALWAYS)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false " +
                "--pull=always .", delegate.getCommandAsString());
    }

    @Test
    public void testBuildSquash() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(OCI)
                .setSquash(true)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file="
                + image.getBuild().getTargetContainerFile() + " --no-cache=false --squash .", delegate.getCommandAsString());
    }

    @Test
    public void testBuildSquashAll() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(OCI)
                .setSquashAll(true)
                .setContainerfileDir("src/test/resources")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file="
                + image.getBuild().getTargetContainerFile() + " --no-cache=false --squash-all .", delegate.getCommandAsString());
    }

    @Test
    public void testBuildWithCustomRootDir() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .setRoot(new File("/some/custom/root/dir"))
                .initAndValidate(mavenProject, log)
                .build();

        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .setFormat(OCI)
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman --root=/some/custom/root/dir build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() +
                        " --no-cache=false .", delegate.getCommandAsString());
    }

    @Test
    public void testBuildWithCustomRunRootDir() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .setRunRoot(new File("/some/custom/runroot/dir"))
                .initAndValidate(mavenProject, log)
                .build();

        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .setFormat(OCI)
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman --runroot=/some/custom/runroot/dir build --tls-verify=true --format=oci --file=" + image.getBuild().getTargetContainerFile() +
                        " --no-cache=false .", delegate.getCommandAsString());
    }

    @Test
    public void testBuildWithCustomRootAndRunRootDir() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder()
                .setTlsVerify(TRUE)
                .setRoot(new File("/some/custom/root/dir"))
                .setRunRoot(new File("/some/custom/runroot/dir"))
                .initAndValidate(mavenProject, log)
                .build();

        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setContainerfileDir("src/test/resources")
                .setFormat(OCI)
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman --root=/some/custom/root/dir --runroot=/some/custom/runroot/dir build --tls-verify=true --format=oci " +
                        "--file=" + image.getBuild().getTargetContainerFile() + " --no-cache=false .",
                delegate.getCommandAsString());
    }

    @Test
    public void testTargetStage() throws MojoExecutionException {
        when(mavenProject.getBuild()).thenReturn(build);
        when(build.getDirectory()).thenReturn("target");

        PodmanConfiguration podmanConfig = new TestPodmanConfigurationBuilder().setTlsVerify(TRUE).initAndValidate(mavenProject, log).build();
        SingleImageConfiguration image = new TestSingleImageConfigurationBuilder("test_image")
                .setFormat(OCI)
                .setLayers(false)
                .setContainerfileDir("src/test/resources")
                .setTargetStage("phase2")
                .initAndValidate(mavenProject, log, true)
                .build();

        String sampleImageHash = "this_would_normally_be_an_image_hash";
        InterceptorCommandExecutorDelegate delegate = new InterceptorCommandExecutorDelegate(Collections.singletonList(sampleImageHash));
        podmanExecutorService = new PodmanExecutorService(log, podmanConfig, delegate);

        podmanExecutorService.build(image);

        Assertions.assertEquals("podman build --tls-verify=true --format=oci --file="
                + image.getBuild().getTargetContainerFile() + " --no-cache=false --layers=false --target=phase2 .", delegate.getCommandAsString());

    }

    private static class InterceptorCommandExecutorDelegate implements CommandExecutorDelegate {

        private final List<String> processOutput;
        private List<String> executedCommands;

        InterceptorCommandExecutorDelegate() {
            this.processOutput = new ArrayList<>();
        }

        InterceptorCommandExecutorDelegate(List<String> processOutput) {
            this.processOutput = processOutput;
        }

        @Override
        public List<String> executeCommand(ProcessExecutor processExecutor) {
            executedCommands = processExecutor.getCommand();
            return processOutput;
        }

        String getCommandAsString() {
            return StringUtils.join(executedCommands, " ");
        }

        List<String> getCommand() {
            return executedCommands;
        }
    }
}
