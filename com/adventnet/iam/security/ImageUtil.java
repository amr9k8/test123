package com.adventnet.iam.security;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.IOUtils;

public class ImageUtil {
   private static final Logger LOGGER = Logger.getLogger(ImageUtil.class.getName());
   public static final long DEFAULT_MAX_IMAGE_AREA_IN_PIXELS = 36000000L;
   public static final int DEFAULT_MAX_SUB_IMAGES = 25;

   public static BufferedImage getBufferedImageWithDimensionsCheck(File imgFile) throws IOException {
      return getBufferedImageWithDimensionsCheckAPI(imgFile, 36000000L, 1);
   }

   public static BufferedImage getBufferedImageWithDimensionsCheck(File imgFile, long maxImgAreaInPixels) throws IOException {
      return getBufferedImageWithDimensionsCheckAPI(imgFile, maxImgAreaInPixels, 1);
   }

   public static BufferedImage getBufferedImageWithDimensionsCheck(String base64URIString) throws IOException {
      return getBufferedImageWithDimensionsCheckAPI(base64URIString, 36000000L, 1);
   }

   public static BufferedImage getBufferedImageWithDimensionsCheck(String base64URIString, long maxImgAreaInPixels) throws IOException {
      return getBufferedImageWithDimensionsCheckAPI(base64URIString, maxImgAreaInPixels, 1);
   }

   private static BufferedImage getBufferedImageWithDimensionsCheckAPI(Object imgData, long maxImgAreaInPixels, int imagesLimit) throws IOException {
      if (SecurityUtil.isValid(imgData)) {
         ImageReader reader = getDimensionsCheckedImageReader(imgData, maxImgAreaInPixels, imagesLimit);
         if (reader != null) {
            return reader.read(0);
         } else {
            LOGGER.log(Level.SEVERE, "INVALID ARGUMENTS PASSED : Incorrect ImageData value is passed");
            throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
         }
      } else {
         LOGGER.log(Level.SEVERE, "INVALID ARGUMENTS PASSED : Null/Empty value is passed");
         throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
      }
   }

   public static boolean checkDimensions(Object imgData, long maxImgAreaInPixels, int imagesLimit) throws IOException {
      ImageReader reader = getDimensionsCheckedImageReader(imgData, maxImgAreaInPixels, imagesLimit);
      if (reader != null) {
         reader.dispose();
         if (reader.getInput() instanceof ImageInputStream) {
            ImageInputStream inputStream = (ImageInputStream)reader.getInput();
            inputStream.close();
            return true;
         }
      }

      return false;
   }

   private static ImageReader getDimensionsCheckedImageReader(Object imgData, long maxImgAreaInPixels, int imagesLimit) throws IOException {
      ImageInputStream stream = null;
      if (SecurityUtil.isValid(imgData)) {
         byte[] byteValue = null;
         if (imgData instanceof String && ((String)imgData).contains("base64,")) {
            String encodingPrefix = "base64,";
            String value = imgData.toString();
            int contentStartIndex = value.indexOf(encodingPrefix) + encodingPrefix.length();
            byteValue = Base64.decodeBase64(value.substring(contentStartIndex));
            stream = ImageIO.createImageInputStream(new ByteArrayInputStream(byteValue));
         } else if (imgData instanceof File) {
            stream = ImageIO.createImageInputStream(imgData);
         } else if (imgData instanceof InputStream) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            IOUtils.copy((InputStream)imgData, baos);
            byteValue = baos.toByteArray();
            stream = ImageIO.createImageInputStream(new ByteArrayInputStream(byteValue));
         } else {
            if (!(imgData instanceof ImageInputStream)) {
               throw new UnsupportedOperationException();
            }

            stream = (ImageInputStream)imgData;
         }

         if (stream != null) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (readers.hasNext()) {
               ImageReader reader = readers.next();
               reader.setInput(stream, false, true);
               int numImages = reader.getNumImages(true);
               if (numImages > imagesLimit) {
                  LOGGER.log(Level.SEVERE, "SUB IMAGES_LIMIT_EXCEEDED : {0} MAX_LIMIT_ALLOWED : {1}", new Object[]{numImages, imagesLimit});
                  throw new IAMSecurityException("SUBIMAGES_LIMIT_EXCEEDED");
               }

               for (int imageIndex = 0; imageIndex < numImages; imageIndex++) {
                  int width = reader.getWidth(imageIndex);
                  int height = reader.getHeight(imageIndex);
                  BigInteger imageAreaInPixels = BigInteger.valueOf(width).multiply(BigInteger.valueOf(height));
                  if (imageAreaInPixels.compareTo(BigInteger.valueOf(maxImgAreaInPixels)) == 1) {
                     LOGGER.log(
                        Level.SEVERE, "IMAGE_DIMENSIONS_EXCEEDED : {0} MAX_DIMENSIONS_ALLOWED : {1}", new Object[]{imageAreaInPixels, maxImgAreaInPixels}
                     );
                     throw new IAMSecurityException("IMAGE_DIMENSIONS_EXCEEDED");
                  }
               }

               return reader;
            }

            throw new IAMSecurityException("UNSUPPORTED_IMAGE_FORMAT");
         }

         LOGGER.log(Level.SEVERE, "INVALID ARGUMENTS PASSED : Incorrect ImageData value is passed");
      } else {
         LOGGER.log(Level.SEVERE, "INVALID ARGUMENTS PASSED : Null/Empty value is passed");
      }

      throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
   }
}
