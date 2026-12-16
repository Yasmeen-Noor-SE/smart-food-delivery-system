package com.example.smartfooddeliverysystem.repository.storage;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import java.io.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.Properties;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FileStorageServiceTest {
    private static final String PUBLIC="https://storage.example.test/storage/v1/object/public/restaurant-files/photo.png";
    @TempDir Path directory;
    private HttpClient client;
    private HttpResponse<Void> response;
    private FileStorageService service;
    private File file;
    @BeforeEach
    void setUp() throws Exception {
        client=mock(HttpClient.class);
        response=mock(HttpResponse.class);
        when(client.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any())).thenReturn(response);
        when(response.statusCode()).thenReturn(200);
        service=new FileStorageService(properties("https://storage.example.test///","test-key"),client);
        file=directory.resolve("photo.png").toFile();
        Files.write(file.toPath(),new byte[]{1,2,3});
    }
    @AfterEach
    void clearInterrupt() { Thread.interrupted(); }
    private Properties properties(String url,String key) {
        Properties properties=new Properties();
        properties.setProperty("supabase.url",url);
        properties.setProperty("supabase.apikey",key);
        return properties;
    }
    private HttpRequest sentRequest() throws Exception {
        ArgumentCaptor<HttpRequest> request=ArgumentCaptor.forClass(HttpRequest.class);
        verify(client).send(request.capture(),org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any());
        return request.getValue();
    }

    @Test
    void testStripTrailingSlashesPreservesInteriorSlashes() {
        String base = "https://storage.example.test/base//path";
        assertEquals(base, FileStorageService.stripTrailingSlashes(base));
        assertEquals(base, FileStorageService.stripTrailingSlashes(base + "/"));
        assertEquals(base, FileStorageService.stripTrailingSlashes(base + "///"));
        assertEquals("", FileStorageService.stripTrailingSlashes(""));
        assertEquals("", FileStorageService.stripTrailingSlashes("///"));
    }

    @Test
    void testUploadBuildsAuthenticatedPostAndReturnsPublicUrl() throws Exception {
        assertEquals(PUBLIC,service.uploadFile(file,"photo.png"));
        HttpRequest request=sentRequest();
        assertEquals("POST",request.method());
        assertEquals("https://storage.example.test/storage/v1/object/restaurant-files/photo.png",request.uri().toString());
        assertEquals("Bearer test-key",request.headers().firstValue("Authorization").orElseThrow());
        assertEquals("test-key",request.headers().firstValue("apikey").orElseThrow());
        assertEquals(Duration.ofSeconds(30),request.timeout().orElseThrow());
        assertEquals(3,request.bodyPublisher().orElseThrow().contentLength());
        assertEquals("image/png",request.headers().firstValue("Content-Type").orElseThrow());
    }

    @Test
    void testUploadEncodesSpacesInDestination() throws Exception {
        assertTrue(service.uploadFile(file,"folder/my photo.png").endsWith("folder/my%20photo.png"));
    }

    @Test
    void testUploadUsesBinaryContentTypeForUnknownExtension() throws Exception {
        File unknown=directory.resolve("payload.unknownextension123").toFile();
        Files.writeString(unknown.toPath(),"data");
        service.uploadFile(unknown,"payload.bin");
        assertEquals("application/octet-stream",sentRequest().headers().firstValue("Content-Type").orElseThrow());
    }

    @Test
    void testUploadRejectsNullFile() throws Exception {
        assertThrows(UncheckedIOException.class,()->service.uploadFile(null,"photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsMissingFile() throws Exception {
        assertThrows(UncheckedIOException.class,()->service.uploadFile(directory.resolve("missing.png").toFile(),"photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsEmptyFile() throws Exception {
        Files.write(file.toPath(),new byte[0]);
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
    }

    @Test
    void testUploadRejectsOversizedFile() throws Exception {
        try(RandomAccessFile output=new RandomAccessFile(file,"rw")) { output.setLength(10L*1024*1024+1); }
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadAcceptsExactMaximumSize() throws Exception {
        try(RandomAccessFile output=new RandomAccessFile(file,"rw")) { output.setLength(10L*1024*1024); }
        assertEquals(PUBLIC,service.uploadFile(file,"photo.png"));
    }

    @Test
    void testUploadRejectsNullDestination() throws Exception {
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,null));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsBlankDestination() throws Exception {
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file," "));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsAbsoluteDestination() throws Exception {
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"/photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsTraversalDestination() throws Exception {
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"folder/../photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsMissingUrl() throws Exception {
        service=new FileStorageService(properties("","key"),client);
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsMissingKey() throws Exception {
        service=new FileStorageService(properties("https://storage.example.test",""),client);
        assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testUploadRejectsHttp199() throws Exception {
        when(response.statusCode()).thenReturn(199);
        var error=assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        assertTrue(error.getMessage().contains("HTTP 199"));
    }

    @Test
    void testUploadRejectsHttp300() throws Exception {
        when(response.statusCode()).thenReturn(300);
        var error=assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        assertTrue(error.getMessage().contains("HTTP 300"));
    }

    @Test
    void testUploadHandlesNetworkFailure() throws Exception {
        Exception failure=new IOException("offline");
        when(client.send(any(HttpRequest.class),org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any())).thenThrow(failure);
        var error=assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        assertTrue(error.getCause()==failure || error.getCause().getCause()==failure);
    }

    @Test
    void testUploadHandlesInterruption() throws Exception {
        Exception failure=new InterruptedException("cancelled");
        when(client.send(any(HttpRequest.class),org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any())).thenThrow(failure);
        var error=assertThrows(UncheckedIOException.class,()->service.uploadFile(file,"photo.png"));
        assertTrue(Thread.currentThread().isInterrupted());
        assertTrue(error.getCause()==failure || error.getCause().getCause()==failure);
    }

    @Test
    void testDeleteBuildsAuthenticatedDeleteRequest() throws Exception {
        assertTrue(service.deleteFile(PUBLIC));
        HttpRequest request=sentRequest();
        assertEquals("DELETE",request.method());
        assertEquals("https://storage.example.test/storage/v1/object/restaurant-files/photo.png",request.uri().toString());
        assertEquals("Bearer test-key",request.headers().firstValue("Authorization").orElseThrow());
    }

    @Test
    void testDeleteRejectsNullUrl() throws Exception {
        assertFalse(service.deleteFile(null));
        verifyNoInteractions(client);
    }

    @Test
    void testDeleteRejectsForeignUrl() throws Exception {
        assertFalse(service.deleteFile("https://other.example.test/photo.png"));
        verifyNoInteractions(client);
    }

    @Test
    void testDeleteHandlesHttp199() throws Exception {
        when(response.statusCode()).thenReturn(199);
        assertEquals(false,service.deleteFile(PUBLIC));
    }

    @Test
    void testDeleteHandlesHttp299() throws Exception {
        when(response.statusCode()).thenReturn(299);
        assertEquals(true,service.deleteFile(PUBLIC));
    }

    @Test
    void testDeleteHandlesHttp300() throws Exception {
        when(response.statusCode()).thenReturn(300);
        assertEquals(false,service.deleteFile(PUBLIC));
    }

    @Test
    void testDeleteHandlesIoFailure() throws Exception {
        when(client.send(any(HttpRequest.class),org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any())).thenThrow(new IOException("offline"));
        assertFalse(service.deleteFile(PUBLIC));
    }

    @Test
    void testDeleteHandlesRuntimeFailure() throws Exception {
        when(client.send(any(HttpRequest.class),org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any())).thenThrow(new IllegalStateException("failed"));
        assertFalse(service.deleteFile(PUBLIC));
    }

    @Test
    void testDeleteHandlesInterruption() throws Exception {
        when(client.send(any(HttpRequest.class),org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<Void>>any())).thenThrow(new InterruptedException("cancelled"));
        assertFalse(service.deleteFile(PUBLIC));
        assertTrue(Thread.currentThread().isInterrupted());
    }

    @Test
    void testDeleteHandlesMissingConfiguration() throws Exception {
        service=new FileStorageService(properties("https://storage.example.test",""),client);
        assertFalse(service.deleteFile(PUBLIC));
    }

    @Test
    void testDefaultConstructorLoadsConfigurationWithoutSendingRequests() throws Exception {
        HttpClient.Builder builder=mock(HttpClient.Builder.class);
        when(builder.connectTimeout(Duration.ofSeconds(10))).thenReturn(builder);
        when(builder.build()).thenReturn(client);
        try(var clients=mockStatic(HttpClient.class)) {
            clients.when(HttpClient::newBuilder).thenReturn(builder);
            assertNotNull(new FileStorageService());
            verify(builder).connectTimeout(Duration.ofSeconds(10));
            verifyNoInteractions(client);
        }
    }
}
