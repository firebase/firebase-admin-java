package com.google.firebase.cloud;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.api.core.ApiFuture;
import com.google.api.gax.grpc.GaxGrpcProperties;
import com.google.api.gax.rpc.FixedHeaderProvider;
import com.google.api.gax.rpc.HeaderProvider;
import com.google.api.gax.rpc.UnimplementedException;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.ImplFirebaseTrampolines;
import com.google.firebase.TestOnlyImplFirebaseTrampolines;
import com.google.firebase.auth.MockGoogleCredentials;
import com.google.firebase.internal.SdkUtils;
import com.google.firebase.testing.ServiceAccount;
import io.grpc.HandlerRegistry;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerCall;
import io.grpc.ServerMethodDefinition;
import io.grpc.Status;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.After;
import org.junit.Test;

public class FirestoreClientTest {

  private static final String EXPECTED_METRICS_TOKEN = "fire-admin/" + SdkUtils.getVersion();
  private static final String EXPECTED_GRPC_USER_AGENT_SUFFIX =
      "grpc-java-netty/" + GaxGrpcProperties.getGrpcVersion();
  private static final Metadata.Key<String> API_CLIENT_KEY =
      Metadata.Key.of("x-goog-api-client", Metadata.ASCII_STRING_MARSHALLER);
  private static final Metadata.Key<String> USER_AGENT_KEY =
      Metadata.Key.of("user-agent", Metadata.ASCII_STRING_MARSHALLER);
  private static final Metadata.Key<String> RESOURCE_PREFIX_KEY =
      Metadata.Key.of("google-cloud-resource-prefix", Metadata.ASCII_STRING_MARSHALLER);
  private static final MethodDescriptor.Marshaller<byte[]> RAW_MARSHALLER =
      new MethodDescriptor.Marshaller<byte[]>() {
        @Override
        public InputStream stream(byte[] value) {
          return new ByteArrayInputStream(value);
        }

        @Override
        public byte[] parse(InputStream stream) {
          return new byte[0];
        }
      };

  private static final FirestoreOptions FIRESTORE_OPTIONS = FirestoreOptions.newBuilder()
      // Setting credentials is not required (they get overridden by Admin SDK), but without
      // this Firestore logs an ugly warning during tests.
      .setCredentials(new MockGoogleCredentials("test-token"))
      .setDatabaseId("differedDefaultDatabaseId")
      .build();

  @After
  public void tearDown() {
    TestOnlyImplFirebaseTrampolines.clearInstancesForTest();
  }

  @Test
  public void testExplicitProjectId() throws IOException {
    final String databaseId = "databaseIdInTestExplicitProjectId";
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
        .setProjectId("explicit-project-id")
        .setFirestoreOptions(FIRESTORE_OPTIONS)
        .build());
    Firestore firestore1 = FirestoreClient.getFirestore(app);
    assertEquals("explicit-project-id", firestore1.getOptions().getProjectId());
    assertEquals(FIRESTORE_OPTIONS.getDatabaseId(), firestore1.getOptions().getDatabaseId());

    assertSame(firestore1, FirestoreClient.getFirestore());

    Firestore firestore2 = FirestoreClient.getFirestore(app, databaseId);
    assertEquals("explicit-project-id", firestore2.getOptions().getProjectId());
    assertEquals(databaseId, firestore2.getOptions().getDatabaseId());

    assertSame(firestore2, FirestoreClient.getFirestore(databaseId));

    assertNotSame(firestore1, firestore2);
  }

  @Test
  public void testServiceAccountProjectId() throws IOException {
    final String databaseId = "databaseIdInTestServiceAccountProjectId";
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
        .setFirestoreOptions(FIRESTORE_OPTIONS)
        .build());
    Firestore firestore1 = FirestoreClient.getFirestore(app);
    assertEquals("mock-project-id", firestore1.getOptions().getProjectId());
    assertEquals(FIRESTORE_OPTIONS.getDatabaseId(), firestore1.getOptions().getDatabaseId());

    assertSame(firestore1, FirestoreClient.getFirestore());

    Firestore firestore2 = FirestoreClient.getFirestore(app, databaseId);
    assertEquals("mock-project-id", firestore2.getOptions().getProjectId());
    assertEquals(databaseId, firestore2.getOptions().getDatabaseId());

    assertSame(firestore2, FirestoreClient.getFirestore(databaseId));

    assertNotSame(firestore1, firestore2);
  }

  @Test
  public void testAbsentFirestoreOptions() throws Exception {
    String projectId = "test-proj";
    FirebaseOptions options = FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
        .setProjectId(projectId)
        .build();

    FirebaseApp.initializeApp(options);
    Firestore firestore = FirestoreClient.getFirestore();
    assertEquals(projectId, firestore.getOptions().getProjectId());
    assertEquals("(default)", firestore.getOptions().getDatabaseId());
  }

  @Test
  public void testFirestoreOptions() throws IOException {
    final String databaseId = "databaseIdInTestFirestoreOptions";
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
        .setProjectId("explicit-project-id")
        .setFirestoreOptions(FIRESTORE_OPTIONS)
        .build());
    Firestore firestore1 = FirestoreClient.getFirestore(app);
    assertEquals("explicit-project-id", firestore1.getOptions().getProjectId());
    assertEquals(FIRESTORE_OPTIONS.getDatabaseId(), firestore1.getOptions().getDatabaseId());

    assertSame(firestore1, FirestoreClient.getFirestore());

    Firestore firestore2 = FirestoreClient.getFirestore(app, databaseId);
    assertEquals("explicit-project-id", firestore2.getOptions().getProjectId());
    assertEquals(databaseId, firestore2.getOptions().getDatabaseId());

    assertSame(firestore2, FirestoreClient.getFirestore(databaseId));

    assertNotSame(firestore1, firestore2);
  }

  @Test
  public void testFirestoreOptionsOverride() throws IOException {
    final String databaseId = "databaseIdInTestFirestoreOptions";
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
        .setProjectId("explicit-project-id")
        .setFirestoreOptions(FirestoreOptions.newBuilder()
            .setProjectId("other-project-id")
            .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
            .build())
        .build());
    Firestore firestore1 = FirestoreClient.getFirestore(app);
    assertEquals("explicit-project-id", firestore1.getOptions().getProjectId());
    assertSame(ImplFirebaseTrampolines.getCredentials(app),
        firestore1.getOptions().getCredentialsProvider().getCredentials());
    assertEquals("(default)", firestore1.getOptions().getDatabaseId());

    assertSame(firestore1, FirestoreClient.getFirestore());

    Firestore firestore2 = FirestoreClient.getFirestore(app, databaseId);
    assertEquals("explicit-project-id", firestore2.getOptions().getProjectId());
    assertSame(ImplFirebaseTrampolines.getCredentials(app),
        firestore2.getOptions().getCredentialsProvider().getCredentials());
    assertEquals(databaseId, firestore2.getOptions().getDatabaseId());

    assertSame(firestore2, FirestoreClient.getFirestore(databaseId));

    assertNotSame(firestore1, firestore2);
  }

  @Test
  public void testAppDelete() throws IOException {
    final String databaseId = "databaseIdInTestAppDelete";
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.fromStream(ServiceAccount.EDITOR.asStream()))
        .setProjectId("mock-project-id")
        .setFirestoreOptions(FIRESTORE_OPTIONS)
        .build());

    Firestore firestore1 = FirestoreClient.getFirestore(app);
    assertNotNull(firestore1);
    assertSame(firestore1, FirestoreClient.getFirestore());

    Firestore firestore2 = FirestoreClient.getFirestore(app, databaseId);
    assertNotNull(firestore2);
    assertSame(firestore2, FirestoreClient.getFirestore(databaseId));

    assertNotSame(firestore1, firestore2);

    DocumentReference document = firestore1.collection("collection").document("doc");
    app.delete();

    assertThrows(IllegalStateException.class, () -> FirestoreClient.getFirestore(app));
    assertThrows(IllegalStateException.class, () -> document.get());
    assertThrows(IllegalStateException.class, () -> FirestoreClient.getFirestore());
    assertThrows(IllegalStateException.class, () -> FirestoreClient.getFirestore(app, databaseId));
    assertThrows(IllegalStateException.class, () -> FirestoreClient.getFirestore(databaseId));
  }

  @Test
  public void testMergeUserAgentHeader() {
    Map<String, String> expectedDefault =
        Collections.singletonMap("user-agent", EXPECTED_METRICS_TOKEN);

    assertEquals(expectedDefault, FirestoreClient.mergeUserAgentHeader(null));
    assertEquals(expectedDefault, FirestoreClient.mergeUserAgentHeader(Collections.emptyMap()));
    assertEquals(
        expectedDefault,
        FirestoreClient.mergeUserAgentHeader(Collections.singletonMap("user-agent", null)));
    assertEquals(
        expectedDefault,
        FirestoreClient.mergeUserAgentHeader(Collections.singletonMap("user-agent", "  \t ")));
    assertEquals(
        ImmutableMap.of("x-custom", "1", "user-agent", EXPECTED_METRICS_TOKEN),
        FirestoreClient.mergeUserAgentHeader(ImmutableMap.of("x-custom", "1")));

    for (String name : ImmutableList.of("user-agent", "User-Agent", "USER-AGENT")) {
      assertEquals(
          ImmutableMap.of("x-custom", "1", "user-agent", "my-app/1.0 " + EXPECTED_METRICS_TOKEN),
          FirestoreClient.mergeUserAgentHeader(
              ImmutableMap.of(name, "  my-app/1.0  ", "x-custom", "1")));
    }

    String alreadyPresent = "my-app/1.0 " + EXPECTED_METRICS_TOKEN + " tail/2";
    assertEquals(
        Collections.singletonMap("user-agent", alreadyPresent),
        FirestoreClient.mergeUserAgentHeader(
            Collections.singletonMap("User-Agent", alreadyPresent)));

    String nonMatching = "my-" + EXPECTED_METRICS_TOKEN + " " + EXPECTED_METRICS_TOKEN + "-beta";
    assertEquals(
        Collections.singletonMap("user-agent", nonMatching + " " + EXPECTED_METRICS_TOKEN),
        FirestoreClient.mergeUserAgentHeader(Collections.singletonMap("user-agent", nonMatching)));
  }

  @Test
  public void testCreateHeaderProviderNullAndDynamic() {
    Map<String, String> expectedDefault =
        Collections.singletonMap("user-agent", EXPECTED_METRICS_TOKEN);

    assertEquals(expectedDefault, FirestoreClient.createHeaderProvider(null).getHeaders());

    FirestoreOptions nullProvider = FirestoreOptions.newBuilder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setHeaderProvider(null)
        .build();
    assertEquals(expectedDefault, FirestoreClient.createHeaderProvider(nullProvider).getHeaders());

    FirestoreOptions emptyProvider = FirestoreOptions.newBuilder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setHeaderProvider(Collections::emptyMap)
        .build();
    assertEquals(expectedDefault, FirestoreClient.createHeaderProvider(emptyProvider).getHeaders());

    AtomicInteger calls = new AtomicInteger();
    AtomicReference<Map<String, String>> headers =
        new AtomicReference<>(ImmutableMap.of("User-Agent", "dyn/1.0", "x-req", "a"));
    FirestoreOptions dynamicOptions = FirestoreOptions.newBuilder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setHeaderProvider(() -> {
          calls.incrementAndGet();
          return headers.get();
        })
        .build();
    HeaderProvider wrapped = FirestoreClient.createHeaderProvider(dynamicOptions);
    assertEquals(0, calls.get());
    assertEquals(
        ImmutableMap.of("x-req", "a", "user-agent", "dyn/1.0 " + EXPECTED_METRICS_TOKEN),
        wrapped.getHeaders());
    headers.set(ImmutableMap.of("x-req", "b"));
    assertEquals(
        ImmutableMap.of("x-req", "b", "user-agent", EXPECTED_METRICS_TOKEN),
        wrapped.getHeaders());
    assertEquals(2, calls.get());

    FirestoreOptions callerOptions = FirestoreOptions.newBuilder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setHeaderProvider(FixedHeaderProvider.create("User-Agent", "caller/1.0"))
        .build();
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setProjectId("test-project")
        .setFirestoreOptions(callerOptions)
        .build());
    assertEquals(
        "caller/1.0 " + EXPECTED_METRICS_TOKEN,
        FirestoreClient.getFirestore(app).getOptions().getUserAgent());
    assertEquals("caller/1.0", callerOptions.getUserAgent());
  }

  @Test
  public void testWireHeaders() throws Exception {
    try (CapturingGrpcServer server = new CapturingGrpcServer()) {
      FirestoreOptions defaultOpts = emulatorOptions(server).build();
      CapturedCall streamCall = captureCall(
          server, "wire-stream", defaultOpts,
          app -> FirestoreClient.getFirestore(app).document("c/d").get());
      assertEquals("google.firestore.v1.Firestore/BatchGetDocuments", streamCall.methodName);
      assertWireHeaders(streamCall, EXPECTED_METRICS_TOKEN, "(default)");

      CapturedCall unaryCall = captureCall(
          server, "wire-unary", defaultOpts,
          app -> FirestoreClient.getFirestore(app).document("c/d").delete());
      assertEquals("google.firestore.v1.Firestore/Commit", unaryCall.methodName);
      assertWireHeaders(unaryCall, EXPECTED_METRICS_TOKEN, "(default)");

      FirestoreOptions customOpts = emulatorOptions(server)
          .setHeaderProvider(FixedHeaderProvider.create("x-custom", "1", "User-Agent", "app/1.0"))
          .build();
      CapturedCall customCall = captureCall(
          server, "wire-custom", customOpts,
          app -> FirestoreClient.getFirestore(app).document("c/d").get());
      assertWireHeaders(customCall, "app/1.0 " + EXPECTED_METRICS_TOKEN, "(default)");
      assertEquals(
          ImmutableList.of("1"),
          headerValues(
              customCall.headers, Metadata.Key.of("x-custom", Metadata.ASCII_STRING_MARSHALLER)));

      FirestoreOptions dedupOpts = emulatorOptions(server)
          .setHeaderProvider(
              FixedHeaderProvider.create("User-Agent", "app/1.0 " + EXPECTED_METRICS_TOKEN))
          .build();
      CapturedCall dedupCall = captureCall(
          server, "wire-dedup", dedupOpts,
          app -> FirestoreClient.getFirestore(app).document("c/d").get());
      assertWireHeaders(dedupCall, "app/1.0 " + EXPECTED_METRICS_TOKEN, "(default)");

      CapturedCall namedDbCall = captureCall(
          server, "wire-named-db", defaultOpts,
          app -> FirestoreClient.getFirestore(app, "analytics-db").document("c/d").get());
      assertWireHeaders(namedDbCall, EXPECTED_METRICS_TOKEN, "analytics-db");
    }
  }

  private static FirestoreOptions.Builder emulatorOptions(CapturingGrpcServer server) {
    return FirestoreOptions.newBuilder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setEmulatorHost("127.0.0.1:" + server.server.getPort());
  }

  private static CapturedCall captureCall(
      CapturingGrpcServer server,
      String appName,
      FirestoreOptions options,
      Function<FirebaseApp, ApiFuture<?>> rpc) throws Exception {
    FirebaseApp app = FirebaseApp.initializeApp(FirebaseOptions.builder()
        .setCredentials(new MockGoogleCredentials("test-token"))
        .setProjectId("test-project")
        .setFirestoreOptions(options)
        .build(), appName);
    try {
      ExecutionException ex = assertThrows(
          ExecutionException.class, () -> rpc.apply(app).get(5, TimeUnit.SECONDS));
      assertTrue(
          "Expected UnimplementedException, got " + ex.getCause(),
          ex.getCause() instanceof UnimplementedException);
      CapturedCall captured = server.calls.poll(5, TimeUnit.SECONDS);
      assertNotNull("Expected server to receive an RPC", captured);
      return captured;
    } finally {
      app.delete();
    }
  }

  private static void assertWireHeaders(
      CapturedCall call, String expectedUserAgentPrefix, String expectedDatabaseId) {
    assertEquals(
        ImmutableList.of(expectedUserAgentPrefix + " " + EXPECTED_GRPC_USER_AGENT_SUFFIX),
        headerValues(call.headers, USER_AGENT_KEY));
    List<String> apiClients = headerValues(call.headers, API_CLIENT_KEY);
    assertEquals(1, apiClients.size());
    String apiClient = apiClients.get(0);
    for (String prefix : ImmutableList.of("gl-java/", "gccl/", "gapic/", "gax/", "grpc/")) {
      assertTrue(apiClient, apiClient.contains(prefix));
    }
    assertFalse(apiClient, apiClient.contains("fire-admin/"));
    assertEquals(
        ImmutableList.of("projects/test-project/databases/" + expectedDatabaseId),
        headerValues(call.headers, RESOURCE_PREFIX_KEY));
  }

  private static List<String> headerValues(Metadata headers, Metadata.Key<String> key) {
    Iterable<String> values = headers.getAll(key);
    return values == null ? Collections.emptyList() : ImmutableList.copyOf(values);
  }

  private static final class CapturedCall {
    final String methodName;
    final Metadata headers;

    CapturedCall(String methodName, Metadata headers) {
      this.methodName = methodName;
      this.headers = headers;
    }
  }

  private static final class CapturingGrpcServer implements AutoCloseable {
    final BlockingQueue<CapturedCall> calls = new LinkedBlockingQueue<>();
    final Server server;

    CapturingGrpcServer() throws IOException {
      this.server = ServerBuilder.forPort(0)
          .fallbackHandlerRegistry(new HandlerRegistry() {
            @Override
            public ServerMethodDefinition<?, ?> lookupMethod(String methodName, String authority) {
              MethodDescriptor<byte[], byte[]> descriptor =
                  MethodDescriptor.<byte[], byte[]>newBuilder()
                      .setType(MethodDescriptor.MethodType.UNKNOWN)
                      .setFullMethodName(methodName)
                      .setRequestMarshaller(RAW_MARSHALLER)
                      .setResponseMarshaller(RAW_MARSHALLER)
                      .build();
              return ServerMethodDefinition.create(descriptor, (call, headers) -> {
                Metadata copy = new Metadata();
                copy.merge(headers);
                calls.add(new CapturedCall(methodName, copy));
                call.close(Status.UNIMPLEMENTED.withDescription("test"), new Metadata());
                return new ServerCall.Listener<byte[]>() {};
              });
            }
          })
          .build()
          .start();
    }

    @Override
    public void close() throws InterruptedException {
      server.shutdownNow();
      server.awaitTermination(5, TimeUnit.SECONDS);
    }
  }
}
