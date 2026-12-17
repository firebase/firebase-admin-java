package com.google.firebase.cloud;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.api.gax.rpc.FixedHeaderProvider;
import com.google.api.gax.rpc.HeaderProvider;
import com.google.api.gax.rpc.NoHeaderProvider;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Strings;
import com.google.firebase.FirebaseApp;
import com.google.firebase.ImplFirebaseTrampolines;
import com.google.firebase.internal.FirebaseService;
import com.google.firebase.internal.NonNull;
import com.google.firebase.internal.Nullable;
import com.google.firebase.internal.SdkUtils;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code FirestoreClient} provides access to Google Cloud Firestore. Use this API to obtain a
 * <a href="https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.Firestore">{@code Firestore}</a>
 * instance, which provides methods for updating and querying data in Firestore.
 *
 * <p>A Google Cloud project ID is required to access Firestore. FirestoreClient determines the
 * project ID from the {@link com.google.firebase.FirebaseOptions} used to initialize the underlying
 * {@link FirebaseApp}. If that is not available, it examines the credentials used to initialize
 * the app. Finally it attempts to get the project ID by looking up the GOOGLE_CLOUD_PROJECT and
 * GCLOUD_PROJECT environment variables. If a project ID cannot be determined by any of these
 * methods, this API will throw a runtime exception.
 */
public class FirestoreClient {

  private static final Logger logger = LoggerFactory.getLogger(FirestoreClient.class);

  private static final String USER_AGENT_HEADER = "user-agent";
  private static final String METRICS_TOKEN = "fire-admin/" + SdkUtils.getVersion();
  private static final HeaderProvider EMPTY_HEADER_PROVIDER = new NoHeaderProvider();
  private static final HeaderProvider DEFAULT_HEADER_PROVIDER =
      FixedHeaderProvider.create(USER_AGENT_HEADER, METRICS_TOKEN);

  private final Firestore firestore;

  private FirestoreClient(FirebaseApp app, String databaseId) {
    checkNotNull(app, "FirebaseApp must not be null");
    String projectId = ImplFirebaseTrampolines.getProjectId(app);
    checkArgument(!Strings.isNullOrEmpty(projectId),
        "Project ID is required for accessing Firestore. Use a service account credential or "
            + "set the project ID explicitly via FirebaseOptions. Alternatively you can also "
            + "set the project ID via the GOOGLE_CLOUD_PROJECT environment variable.");
    FirestoreOptions userOptions = ImplFirebaseTrampolines.getFirestoreOptions(app);
    FirestoreOptions.Builder builder = userOptions != null
        ? userOptions.toBuilder() : FirestoreOptions.newBuilder();
    this.firestore = builder
        // CredentialsProvider has highest priority in FirestoreOptions, so we set that.
        .setCredentialsProvider(
            FixedCredentialsProvider.create(ImplFirebaseTrampolines.getCredentials(app)))
        .setHeaderProvider(createHeaderProvider(userOptions))
        .setProjectId(projectId)
        .setDatabaseId(databaseId)
        .build()
        .getService();
  }

  /**
   * Returns the default Firestore instance associated with the default Firebase app. Returns the
   * same instance for all invocations. The Firestore instance and all references obtained from it
   * becomes unusable, once the default app is deleted.
   *
   * @return A non-null <a href="https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.Firestore">{@code Firestore}</a>
   *     instance.
   */
  @NonNull
  public static Firestore getFirestore() {
    return getFirestore(FirebaseApp.getInstance());
  }

  /**
   * Returns the default Firestore instance associated with the specified Firebase app. For a given
   * app, invocation always returns the same instance. The Firestore instance and all references
   * obtained from it becomes unusable, once the specified app is deleted.
   *
   * @param app A non-null {@link FirebaseApp}.
   * @return A non-null <a href="https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.Firestore">{@code Firestore}</a>
   *     instance.
   */
  @NonNull
  public static Firestore getFirestore(FirebaseApp app) {
    final FirestoreOptions firestoreOptions = ImplFirebaseTrampolines.getFirestoreOptions(app);
    return getFirestore(app, firestoreOptions == null ? null : firestoreOptions.getDatabaseId());
  }

  /**
   * Returns the Firestore instance associated with the specified Firebase app. Returns the same
   * instance for all invocations given the same app and database parameter. The Firestore instance
   * and all references obtained from it becomes unusable, once the specified app is deleted.
   *
   * @param app      A non-null {@link FirebaseApp}.
   * @param database - The name of database.
   * @return A non-null <a href="https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.Firestore">{@code Firestore}</a>
   *     instance.
   */
  @NonNull
  public static Firestore getFirestore(FirebaseApp app, String database) {
    return getInstance(app, database).firestore;
  }

  /**
   * Returns the Firestore instance associated with the default Firebase app. Returns the same
   * instance for all invocations given the same database parameter. The Firestore instance and all
   * references obtained from it becomes unusable, once the default app is deleted.
   *
   * @param database - The name of database.
   * @return A non-null <a href="https://cloud.google.com/java/docs/reference/google-cloud-firestore/latest/com.google.cloud.firestore.Firestore">{@code Firestore}</a>
   *     instance.
   */
  @NonNull
  public static Firestore getFirestore(String database) {
    return getFirestore(FirebaseApp.getInstance(), database);
  }

  // GAX rejects user-supplied x-goog-api-client overrides because google-cloud-firestore sets it
  // via internalHeaderProvider, while user-agent is merged and forwarded to gRPC.
  @VisibleForTesting
  static HeaderProvider createHeaderProvider(@Nullable FirestoreOptions userOptions) {
    if (userOptions == null) {
      return DEFAULT_HEADER_PROVIDER;
    }
    // ServiceOptions has no direct HeaderProvider getter, so delegate lazily per call.
    return () -> mergeUserAgentHeader(
        userOptions.getMergedHeaderProvider(EMPTY_HEADER_PROVIDER).getHeaders());
  }

  @VisibleForTesting
  static Map<String, String> mergeUserAgentHeader(@Nullable Map<String, String> existingHeaders) {
    if (existingHeaders == null || existingHeaders.isEmpty()) {
      return DEFAULT_HEADER_PROVIDER.getHeaders();
    }
    Map<String, String> merged = new LinkedHashMap<>();
    String existingUserAgent = "";
    for (Map.Entry<String, String> entry : existingHeaders.entrySet()) {
      if (USER_AGENT_HEADER.equalsIgnoreCase(entry.getKey())) {
        existingUserAgent = Strings.nullToEmpty(entry.getValue()).trim();
      } else {
        merged.put(entry.getKey(), entry.getValue());
      }
    }
    merged.put(USER_AGENT_HEADER, appendMetricsToken(existingUserAgent));
    return Collections.unmodifiableMap(merged);
  }

  private static String appendMetricsToken(String existingUserAgent) {
    if (existingUserAgent.isEmpty()) {
      return METRICS_TOKEN;
    }
    for (String token : existingUserAgent.split("\\s+")) {
      if (METRICS_TOKEN.equals(token)) {
        return existingUserAgent;
      }
    }
    return existingUserAgent + " " + METRICS_TOKEN;
  }

  private static synchronized FirestoreClient getInstance(FirebaseApp app, String database) {
    FirestoreClientService service = ImplFirebaseTrampolines.getService(app,
        SERVICE_ID, FirestoreClientService.class);
    if (service == null) {
      service = ImplFirebaseTrampolines.addService(app, new FirestoreClientService(app));
    }
    return service.getInstance().get(database);
  }

  private static final String SERVICE_ID = FirestoreClient.class.getName();

  private static class FirestoreClientService extends FirebaseService<FirestoreInstances> {

    FirestoreClientService(FirebaseApp app) {
      super(SERVICE_ID, new FirestoreInstances(app));
    }

    @Override
    public void destroy() {
      instance.destroy();
    }
  }

  private static class FirestoreInstances {

    private final FirebaseApp app;

    private final Map<String, FirestoreClient> clients =
        Collections.synchronizedMap(new HashMap<>());

    private FirestoreInstances(FirebaseApp app) {
      this.app = app;
    }

    FirestoreClient get(String databaseId) {
      return clients.computeIfAbsent(databaseId, id -> new FirestoreClient(app, id));
    }

    void destroy() {
      synchronized (clients) {
        for (FirestoreClient client : clients.values()) {
          try {
            client.firestore.close();
          } catch (Exception e) {
            logger.warn("Error while closing the Firestore instance", e);
          }
        }
        clients.clear();
      }
    }
  }

}
