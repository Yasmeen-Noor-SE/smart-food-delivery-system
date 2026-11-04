package com.example.smartfooddeliverysystem.service;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusinessProofValidatorTest {
    @TempDir Path directory;
    private File pdf() throws IOException {
        Path path=directory.resolve("proof.PDF");
        Files.writeString(path,"%PDF-1.7 test proof");
        return path.toFile();
    }

    @Test
    void testValidateProofAcceptsPdf() throws Exception {
        assertDoesNotThrow(()->BusinessProofValidator.validate(pdf()));
    }

    @Test
    void testValidateProofAcceptsPNG() throws Exception {
        File file=directory.resolve("proof.png").toFile();
        ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"png",file);
        assertDoesNotThrow(()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofAcceptsJPG() throws Exception {
        File file=directory.resolve("proof.jpg").toFile();
        ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"jpeg",file);
        assertDoesNotThrow(()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofAcceptsJPEG() throws Exception {
        File file=directory.resolve("proof.jpeg").toFile();
        ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"jpeg",file);
        assertDoesNotThrow(()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofRejectsNull() throws Exception {
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(null));
    }

    @Test
    void testValidateProofRejectsMissing() throws Exception {
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(directory.resolve("missing.pdf").toFile()));
    }

    @Test
    void testValidateProofRejectsEmpty() throws Exception {
        File file=directory.resolve("empty.pdf").toFile();
        Files.writeString(file.toPath(),"");
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofRejectsFakePdf() throws Exception {
        File file=directory.resolve("fake.pdf").toFile();
        Files.writeString(file.toPath(),"not PDF");
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofRejectsFakeImage() throws Exception {
        File file=directory.resolve("fake.png").toFile();
        Files.writeString(file.toPath(),"invalid image");
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofRejectsUnsupported() throws Exception {
        File file=directory.resolve("proof.txt").toFile();
        Files.writeString(file.toPath(),"hello");
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofRejectsOversizedFile() throws Exception {
        File file=directory.resolve("large.pdf").toFile();
        try(RandomAccessFile output=new RandomAccessFile(file,"rw")) { output.setLength(RestaurantService.MAX_PROOF_BYTES+1); }
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofRejectsUnreadableFile() {
        File file=mock(File.class);
        when(file.isFile()).thenReturn(true);
        when(file.canRead()).thenReturn(false);
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }

    @Test
    void testValidateProofWrapsReadFailure() {
        File file=mock(File.class);
        when(file.isFile()).thenReturn(true);
        when(file.canRead()).thenReturn(true);
        when(file.length()).thenReturn(10L);
        when(file.getName()).thenReturn("proof.pdf");
        when(file.toPath()).thenReturn(directory.resolve("missing.pdf"));
        var error=assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
        assertInstanceOf(IOException.class,error.getCause());
    }

    @Test
    void testValidateProofRejectsImageWithMismatchingExtension() throws Exception {
        File file=directory.resolve("proof.png").toFile();
        ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"jpeg",file);
        assertThrows(IllegalArgumentException.class,()->BusinessProofValidator.validate(file));
    }
}
