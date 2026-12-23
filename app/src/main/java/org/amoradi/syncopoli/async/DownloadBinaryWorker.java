package org.amoradi.syncopoli.async;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import javax.net.ssl.HttpsURLConnection;

public class DownloadBinaryWorker extends Worker {

    public static final String KEY_FILENAME = "filename";
    public static final String KEY_FILE_PATH = "file_path";
    public static final String KEY_ERROR = "error";
    public static final String MAIN_BINARY_BASE_URL = "https://amoradi.org/public/android/arm/";
    public static final String FALLBACK_BINARY_BASE_URL =
            "https://raw.githubusercontent.com/Allespro/armv7-android-tools/refs/heads/master/";

    private static final String TAG = "DownloadBinaryWorker";

    public DownloadBinaryWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        String filename = getInputData().getString(KEY_FILENAME);
        if (filename == null || filename.isEmpty()) {
            return Result.failure(
                    new Data.Builder().putString(KEY_ERROR, "Missing filename").build()
            );
        }

        Context context = getApplicationContext();
        File targetFile = context.getFileStreamPath(filename);

        HttpsURLConnection connection = tryConnect(List.of(() -> connect(MAIN_BINARY_BASE_URL, filename),
                () -> connect(FALLBACK_BINARY_BASE_URL, filename)));

        try {
            Objects.requireNonNull(connection, "unable to establish connection");

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                deleteQuietly(targetFile);
                String msg = "HTTP " + responseCode + " " + connection.getResponseMessage();
                if (responseCode >= 500 || responseCode == 429) {
                    return Result.retry();
                }
                return Result.failure(new Data.Builder().putString(KEY_ERROR, msg).build());
            }

            try (InputStream input = connection.getInputStream();
                 OutputStream output = context.openFileOutput(filename, Context.MODE_PRIVATE)) {

                byte[] buffer = new byte[4096];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (isStopped()) {
                        deleteQuietly(targetFile);
                        return Result.failure(
                                new Data.Builder().putString(KEY_ERROR, "Download cancelled").build()
                        );
                    }
                    output.write(buffer, 0, read);
                }
            }

            if (!targetFile.setExecutable(true, true)) {
                deleteQuietly(targetFile);
                return Result.failure(
                        new Data.Builder().putString(KEY_ERROR, "Unable to set executable").build()
                );
            }

            Data outputData = new Data.Builder()
                    .putString(KEY_FILE_PATH, targetFile.getAbsolutePath())
                    .build();
            return Result.success(outputData);

        } catch (IOException e) {
            Log.w(TAG, "Network/IO error while downloading " + filename, e);
            deleteQuietly(targetFile);
            if (getRunAttemptCount() < 3) {
                return Result.retry();
            }
            return Result.failure(
                    new Data.Builder().putString(KEY_ERROR, e.toString()).build()
            );
        } catch (Exception e) {
            Log.e(TAG, "Unexpected error while downloading " + filename, e);
            deleteQuietly(targetFile);
            return Result.failure(
                    new Data.Builder().putString(KEY_ERROR, e.toString()).build()
            );
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private HttpsURLConnection connect(String urlString, String filename) {
        try {
            URL url = URI.create(urlString + filename).toURL();
            HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(30_000);

            connection.connect();

            return connection;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private HttpsURLConnection tryConnect(List<Supplier<HttpsURLConnection>> connectionSuppliers) {
        for (var connectionSupplier : connectionSuppliers) {
            try {
                return connectionSupplier.get();
            } catch (Throwable t) {
                Log.e(TAG, "Unexpected error while establishing connection ", t);
            }
        }

        return null;
    }
}