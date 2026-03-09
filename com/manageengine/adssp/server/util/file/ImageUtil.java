package com.manageengine.adssp.server.util.file;

import com.adventnet.iam.security.IAMSecurityException;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;
import com.manageengine.adssp.server.exception.ADSSPException;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class ImageUtil {
   private static Logger logger = Logger.getLogger(ImageUtil.class.getName());
   private static final int MAX_WIDTH = 10000;
   private static final int MAX_HEIGHT = 10000;
   private static final String PNG_IMAGE_FILETYPE = "png";
   private static final String MFA_QRCONTENT_PREFIX = "adssponeauthcode=";

   public static String getBase64Image(String imagePath, FileUtil.WHITE_LISTED_FILE_PATHS module) {
      File imageFile = new File(imagePath);

      try {
         String canonicalPath = imageFile.getCanonicalPath();
         if (!FileUtil.isWritePermitted(canonicalPath, module)) {
            throw new ADSSPException("adssp.common.error.access_denied");
         } else if (!imageFile.exists()) {
            return "";
         } else {
            String var7;
            try (InputStream fis = new FileInputStream(imageFile)) {
               byte[] imageBytes = IOUtils.toByteArray(fis);
               var7 = Base64.encodeBase64String(imageBytes);
            }

            return var7;
         }
      } catch (Exception var19) {
         var19.printStackTrace();
         return "";
      }
   }

   private static Dimension extractImageDimension(File imageFile) {
      if (!imageFile.exists()) {
         return null;
      } else {
         try (ImageInputStream imageStream = ImageIO.createImageInputStream(imageFile)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageStream);
            if (readers.hasNext()) {
               ImageReader reader = readers.next();

               Dimension var5;
               try {
                  reader.setInput(imageStream, true, true);
                  var5 = new Dimension(reader.getWidth(0), reader.getHeight(0));
               } finally {
                  reader.dispose();
               }

               return var5;
            }
         } catch (Exception var26) {
            logger.log(Level.SEVERE, "Error reading image file :: " + imageFile, (Throwable)var26);
         }

         return null;
      }
   }

   public static Properties getImageDimension(String imagePath, int defaultWidth, int defaultHeight) {
      Properties props = new Properties();

      try {
         Dimension dimension = extractImageDimension(new File(imagePath));
         if (dimension != null) {
            int width = dimension.width;
            int height = dimension.height;
            if (defaultWidth != -1 && width > defaultWidth) {
               width = defaultWidth;
            }

            if (defaultHeight != -1 && height > defaultHeight) {
               height = defaultHeight;
            }

            props.put("ImageWidth", width);
            props.put("ImageHeight", height);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error reading image dimensions from getImageDimension :: " + imagePath, (Throwable)var7);
      }

      return props;
   }

   public static JSONObject getImageDimension(File imageFile) {
      JSONObject json = new JSONObject();

      try {
         Dimension dimension = extractImageDimension(imageFile);
         if (dimension != null) {
            json.put("ImageWidth", dimension.width);
            json.put("ImageHeight", dimension.height);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error reading image dimensions from: " + imageFile.getAbsolutePath(), (Throwable)var3);
      }

      return json;
   }

   public static boolean isAllowedDimensionRange(File imageFile, Integer allowedWidth, Integer allowedHeight) {
      Dimension dimension = extractImageDimension(imageFile);
      if (dimension != null && dimension.width > 0 && dimension.height > 0) {
         int maxWidthToCheck = allowedWidth != null ? allowedWidth : 10000;
         int maxHeightToCheck = allowedHeight != null ? allowedHeight : 10000;
         if (dimension.width <= maxWidthToCheck && dimension.height <= maxHeightToCheck) {
            long maxTotalPixelsToCheck = maxWidthToCheck * maxHeightToCheck;
            return (long)dimension.width * dimension.height <= maxTotalPixelsToCheck;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static BufferedImage getBufferedImage(File imageFile) {
      return getBufferedImage(imageFile, null, null);
   }

   public static BufferedImage getBufferedImage(File imageFile, Integer allowedWidth, Integer allowedHeight) {
      int maxWidthToCheck = allowedWidth != null ? allowedWidth : 10000;
      int maxHeightToCheck = allowedHeight != null ? allowedHeight : 10000;
      BigInteger maxImgAreaInPixels = BigInteger.valueOf(maxWidthToCheck).multiply(BigInteger.valueOf(maxHeightToCheck));
      BufferedImage bufferedImage = null;

      try (ImageInputStream imageStream = ImageIO.createImageInputStream(imageFile)) {
         Iterator<ImageReader> readers = ImageIO.getImageReaders(imageStream);
         if (readers.hasNext()) {
            ImageReader reader = readers.next();

            try {
               reader.setInput(imageStream, true, true);
               int width = reader.getWidth(0);
               int height = reader.getHeight(0);
               BigInteger imageAreaInPixels = BigInteger.valueOf(width).multiply(BigInteger.valueOf(height));
               if (imageAreaInPixels.compareTo(maxImgAreaInPixels) > 0) {
                  logger.log(Level.SEVERE, "IMAGE_DIMENSIONS_EXCEEDED : {0} MAX_DIMENSIONS_ALLOWED : {1}", new Object[]{imageAreaInPixels, maxImgAreaInPixels});
                  throw new IAMSecurityException("IMAGE_DIMENSIONS_EXCEEDED");
               }

               bufferedImage = reader.read(0);
            } finally {
               reader.dispose();
            }
         } else {
            logger.log(Level.SEVERE, "No suitable ImageReader found for file: {0}", imageFile);
         }
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Error reading image file :: " + imageFile, (Throwable)var32);
      }

      return bufferedImage;
   }

   public static String generateQRCodeForMFA(String qrContent) {
      return getQRImageAsBase64String("adssponeauthcode=" + qrContent, 110);
   }

   public static String getQRImageAsBase64String(String qrContent, int qrSize) {
      try {
         byte[] imageBytes = generateQRBytes(qrContent, qrSize, "png");
         return com.google.api.client.repackaged.org.apache.commons.codec.binary.Base64.encodeBase64String(imageBytes);
      } catch (IOException | WriterException var3) {
         logger.log(Level.SEVERE, ":: Exception in getQRImageAsBase64String :: " + var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   public static void generateQRCode(String qrContent, String imageName, String imageLocation, int qrSize) {
      try {
         byte[] imageBytes = generateQRBytes(qrContent, qrSize, "png");
         File directory = new File(imageLocation);
         if (!directory.exists()) {
            directory.mkdirs();
         }

         File outputFile = new File(directory, imageName);
         Files.write(outputFile.toPath(), imageBytes);
      } catch (IOException | WriterException var7) {
         logger.log(Level.SEVERE, ":: Exception in generateQRCode :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   private static byte[] generateQRBytes(String qrContent, int qrSize, String fileType) throws WriterException, IOException {
      if (fileType == null) {
         fileType = "png";
      }

      String data = new String(qrContent.getBytes(), StandardCharsets.UTF_8);
      Hashtable<EncodeHintType, Object> hintMap = new Hashtable<>();
      hintMap.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8);
      hintMap.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.L);
      BitMatrix matrix = encodeQRCode(data, BarcodeFormat.QR_CODE, qrSize, qrSize, hintMap);
      int width = matrix.getWidth();
      BufferedImage image = new BufferedImage(width, width, 1);
      Graphics2D graphics = null;

      try {
         graphics = image.createGraphics();
         graphics.setColor(Color.WHITE);
         graphics.fillRect(0, 0, width, width);
         graphics.setColor(Color.BLACK);

         for (int y = 0; y < width; y++) {
            for (int x = 0; x < width; x++) {
               if (matrix.get(x, y)) {
                  graphics.fillRect(x, y, 1, 1);
               }
            }
         }
      } finally {
         if (graphics != null) {
            graphics.dispose();
         }
      }

      byte[] var11;
      try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
         ImageIO.write(image, fileType, os);
         var11 = os.toByteArray();
      } finally {
         if (image != null) {
            image.flush();
         }
      }

      return var11;
   }

   private static BitMatrix encodeQRCode(String contents, BarcodeFormat format, int width, int height, Hashtable hints) throws WriterException {
      if (contents.length() == 0) {
         throw new IllegalArgumentException("Found empty contents");
      } else if (format != BarcodeFormat.QR_CODE) {
         throw new IllegalArgumentException("Can only encode QR_CODE, but got " + format);
      } else if (width >= 0 && height >= 0) {
         ErrorCorrectionLevel errorCorrectionLevel = ErrorCorrectionLevel.L;
         int quietZone = 1;
         if (hints != null) {
            ErrorCorrectionLevel requestedECLevel = (ErrorCorrectionLevel)hints.get(EncodeHintType.ERROR_CORRECTION);
            if (requestedECLevel != null) {
               errorCorrectionLevel = requestedECLevel;
            }
         }

         QRCode code = Encoder.encode(contents, errorCorrectionLevel, hints);
         return renderQRCodeResult(code, width, height, quietZone);
      } else {
         throw new IllegalArgumentException("Requested dimensions are too small: " + width + 'x' + height);
      }
   }

   private static BitMatrix renderQRCodeResult(QRCode code, int width, int height, int quietZone) {
      ByteMatrix input = code.getMatrix();
      if (input == null) {
         throw new IllegalStateException();
      } else {
         int inputWidth = input.getWidth();
         int inputHeight = input.getHeight();
         int qrWidth = inputWidth + quietZone * 2;
         int qrHeight = inputHeight + quietZone * 2;
         int outputWidth = Math.max(width, qrWidth);
         int outputHeight = Math.max(height, qrHeight);
         int multiple = Math.min(outputWidth / qrWidth, outputHeight / qrHeight);
         int leftPadding = (outputWidth - inputWidth * multiple) / 2;
         int topPadding = (outputHeight - inputHeight * multiple) / 2;
         BitMatrix output = new BitMatrix(outputWidth, outputHeight);
         int inputY = 0;

         for (int outputY = topPadding; inputY < inputHeight; outputY += multiple) {
            int inputX = 0;

            for (int outputX = leftPadding; inputX < inputWidth; outputX += multiple) {
               if (input.get(inputX, inputY) == 1) {
                  output.setRegion(outputX, outputY, multiple, multiple);
               }

               inputX++;
            }

            inputY++;
         }

         return output;
      }
   }
}
