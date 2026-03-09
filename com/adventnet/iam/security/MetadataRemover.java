package com.adventnet.iam.security;

import com.zoho.security.util.CommonUtil;
import com.zoho.waf.util.StringUtil;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.imaging.ImageFormats;
import org.apache.commons.imaging.ImageReadException;
import org.apache.commons.imaging.ImageWriteException;
import org.apache.commons.imaging.Imaging;
import org.apache.commons.imaging.common.ImageMetadata;
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata;
import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter;
import org.apache.commons.imaging.formats.jpeg.iptc.JpegIptcRewriter;
import org.apache.commons.imaging.formats.tiff.TiffField;
import org.apache.commons.imaging.formats.tiff.TiffImageMetadata;
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet;

public class MetadataRemover {
   private static final Logger LOGGER = Logger.getLogger(MetadataRemover.class.getName());
   private static final char EXTENSION_SEPARATOR = '.';
   private static final ThreadLocal<ExifRewriter> EXIF_REWRITER = new ThreadLocal<>();

   public static ExifRewriter getExifRewriter() {
      try {
         if (EXIF_REWRITER.get() == null) {
            ExifRewriter exifRewriter = new ExifRewriter();
            EXIF_REWRITER.set(exifRewriter);
         }
      } catch (Exception var1) {
         LOGGER.log(Level.WARNING, null, var1);
      }

      return EXIF_REWRITER.get();
   }

   public static void removeExif(File file) throws IOException {
      removeOrUpdateMetadata(file, SecurityUtil.getMimeTypeUsingTika(file, file.getName()), null);
   }

   public static InputStream removeExif(InputStream inputstream) throws IOException {
      return removeMetadata(inputstream, null, null);
   }

   public static void removeMetadata(File file, String policyName, String contextPath) throws IOException {
      Map<String, List<String>> metadataRemovalMap = getMetadataRemovalMap(policyName, contextPath);
      removeOrUpdateMetadata(file, SecurityUtil.getMimeTypeUsingTika(file, file.getName()), metadataRemovalMap);
   }

   public static InputStream removeMetadata(InputStream inputstream, String policyName, String contextPath) throws IOException {
      String contentType = null;
      File originalFile = null;

      try {
         Map<String, List<String>> metadataRemovalMap = getMetadataRemovalMap(policyName, contextPath);
         originalFile = createTempFile("original_stream");
         Files.copy(inputstream, originalFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
         contentType = SecurityUtil.getMimeTypeUsingTika(originalFile, null);
         metadataHandler(originalFile, contentType, metadataRemovalMap);
      } catch (IAMSecurityException var15) {
         throw var15;
      } catch (Exception var16) {
         LOGGER.log(
            Level.WARNING,
            "Unable to remove EXIF for contentType :{0} , Error :{1}. Skipping and returning original inputstream.",
            new Object[]{contentType, var16.getMessage()}
         );
      } finally {
         try {
            if (originalFile != null && originalFile.exists()) {
               new FileInputStream(originalFile);
               Files.delete(originalFile.toPath());
            }
         } catch (Exception var14) {
            LOGGER.log(Level.INFO, var14.getMessage());
         }
      }

      return inputstream;
   }

   protected static void removeOrUpdateMetadata(File file, String contentType, Map<String, List<String>> metadataRemovalMap) {
      try {
         metadataHandler(file, contentType, metadataRemovalMap);
      } catch (IAMSecurityException var4) {
         throw var4;
      } catch (Exception var5) {
         LOGGER.log(
            Level.WARNING,
            "Unable to remove EXIF for contentType :{0} , Error :{1}. Skipping and returning original file.",
            new Object[]{contentType, var5.getMessage()}
         );
      }
   }

   protected static void metadataHandler(File file, String contentType, Map<String, List<String>> metadataRemovalMap) {
      File tmpInputFile = null;
      File intermediateFile = null;
      File outputFile = null;
      BufferedOutputStream os = null;
      BufferedOutputStream intermediateOS = null;
      boolean returnOriginalFile = false;

      try {
         if (!"image/jpeg".equals(contentType) && !"image/tiff".equals(contentType)) {
            returnOriginalFile = true;
         } else {
            Map<String, Object> params = new HashMap<>();
            params.put("READ_THUMBNAILS", Boolean.FALSE);
            ImageMetadata metadata = Imaging.getMetadata(file, params);
            if (metadata == null) {
               LOGGER.log(Level.WARNING, "No metadata found for content-type: {0}, Skipping and returning original file.", new Object[]{contentType});
               returnOriginalFile = true;
            } else {
               tmpInputFile = createTempFile(removeExtension(file.getName()));
               Files.copy(file.toPath(), tmpInputFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
               outputFile = createTempFile("output_file_" + removeExtension(file.getName()));
               os = new BufferedOutputStream(new FileOutputStream(outputFile));
               if (metadataRemovalMap != null) {
                  boolean isMetadataUpdatedForTiff = false;
                  if (metadataRemovalMap.containsKey("exif")) {
                     List<String> exifFieldsToRetain = metadataRemovalMap.get("exif");
                     TiffOutputSet outputSet = null;
                     if (exifFieldsToRetain != null) {
                        outputSet = getOutputSet(metadata, contentType, exifFieldsToRetain);
                     }

                     if (contentType.equalsIgnoreCase("image/jpeg")) {
                        intermediateFile = createTempFile("intermediate_file");
                        intermediateOS = new BufferedOutputStream(new FileOutputStream(intermediateFile));
                        if (outputSet != null) {
                           getExifRewriter().updateExifMetadataLossy(tmpInputFile, intermediateOS, outputSet);
                        } else {
                           getExifRewriter().removeExifMetadata(tmpInputFile, intermediateOS);
                        }
                     } else if (contentType.equalsIgnoreCase("image/tiff")) {
                        BufferedImage img = Imaging.getBufferedImage(tmpInputFile);
                        if (outputSet != null) {
                           Map<String, Object> retainingFields = new HashMap<>();
                           retainingFields.put("EXIF", outputSet);
                           Imaging.writeImage(img, os, ImageFormats.TIFF, retainingFields);
                        } else {
                           Imaging.writeImage(img, os, ImageFormats.TIFF, null);
                        }

                        isMetadataUpdatedForTiff = true;
                     }
                  }

                  if (intermediateOS != null) {
                     intermediateOS.close();
                  }

                  if (metadataRemovalMap.containsKey("iptc")) {
                     if (contentType.equalsIgnoreCase("image/jpeg")) {
                        if (intermediateFile != null) {
                           new JpegIptcRewriter().removeIPTC(intermediateFile, os);
                        } else {
                           new JpegIptcRewriter().removeIPTC(tmpInputFile, os);
                        }
                     } else if (contentType.equalsIgnoreCase("image/tiff") && !isMetadataUpdatedForTiff) {
                        BufferedImage img = Imaging.getBufferedImage(tmpInputFile);
                        Imaging.writeImage(img, os, ImageFormats.TIFF, null);
                     }
                  } else if (intermediateFile != null) {
                     Files.copy(intermediateFile.toPath(), outputFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                  }
               } else if (contentType.equalsIgnoreCase("image/jpeg")) {
                  getExifRewriter().removeExifMetadata(tmpInputFile, os);
               } else if (contentType.equalsIgnoreCase("image/tiff")) {
                  BufferedImage img = Imaging.getBufferedImage(tmpInputFile);
                  Imaging.writeImage(img, os, ImageFormats.TIFF, null);
               }
            }
         }
      } catch (IAMSecurityException var25) {
         throw var25;
      } catch (Exception var26) {
         LOGGER.log(
            Level.WARNING,
            "Unable to remove EXIF for contentType :{0} , Error :{1}. Skipping and returning original file.",
            new Object[]{contentType, var26.getMessage()}
         );
         returnOriginalFile = true;
      } finally {
         try {
            if (os != null) {
               os.close();
            }

            if (!returnOriginalFile) {
               Files.copy(outputFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            if (outputFile != null && outputFile.exists()) {
               Files.delete(outputFile.toPath());
            }

            if (tmpInputFile != null && tmpInputFile.exists()) {
               Files.delete(tmpInputFile.toPath());
            }

            if (intermediateFile != null && intermediateFile.exists()) {
               Files.delete(intermediateFile.toPath());
            }
         } catch (Exception var24) {
            LOGGER.log(Level.INFO, var24.getMessage());
         }
      }
   }

   private static Map<String, List<String>> getMetadataRemovalMap(String policyName, String contextPath) {
      Map<String, List<String>> metadataRemovalMap = null;
      if (policyName != null && contextPath != null) {
         for (String policy : SecurityUtil.getStringAsList(policyName, ",")) {
            MetadataRemovalPolicy metadataRemovalPolicy = SecurityFilterProperties.getInstance(contextPath).getMetadataRemovalPolicy(policy);
            if (metadataRemovalPolicy == null) {
               LOGGER.log(Level.SEVERE, "Incorrect configuration - \"MetadataRemovalPolicy\" is not configured for policy name :: {0}", new Object[]{policy});
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            if (metadataRemovalMap == null) {
               metadataRemovalMap = new HashMap<>();
               metadataRemovalMap.put(metadataRemovalPolicy.getType(), metadataRemovalPolicy.getExcludedFields());
            } else if (metadataRemovalMap.containsKey(metadataRemovalPolicy.getType())) {
               List<String> excludedFields = metadataRemovalMap.get(metadataRemovalPolicy.getType());
               excludedFields.addAll(metadataRemovalPolicy.getExcludedFields());
            } else {
               metadataRemovalMap.put(metadataRemovalPolicy.getType(), metadataRemovalPolicy.getExcludedFields());
            }
         }
      }

      return metadataRemovalMap;
   }

   private static TiffOutputSet getOutputSet(ImageMetadata metadata, String contentType, List<String> exifFieldsToRetain) throws ImageReadException, IOException, ImageWriteException {
      TiffImageMetadata exifData = null;
      if (contentType.equalsIgnoreCase("image/jpeg") && metadata instanceof JpegImageMetadata) {
         exifData = ((JpegImageMetadata)metadata).getExif();
      } else {
         if (!contentType.equalsIgnoreCase("image/tiff") || !(metadata instanceof TiffImageMetadata)) {
            throw new IAMSecurityException("UNSUPPORTED_IMAGE_FORMAT");
         }

         exifData = (TiffImageMetadata)metadata;
      }

      TiffOutputSet outputSet = exifData.getOutputSet();

      for (TiffField field : exifData.getAllFields()) {
         if (!exifFieldsToRetain.contains(StringUtil.toLowerCase(field.getTagName()))) {
            outputSet.removeField(field.getTag());
         }
      }

      return outputSet;
   }

   private static File createTempFile(String suffix) throws IOException {
      return new File(
         SecurityFilterProperties.getTemporaryDir(), "SFEXIF_" + CommonUtil.getSecureRandomNumber() + "_" + System.currentTimeMillis() + "_" + suffix + ".tmp"
      );
   }

   private static String removeExtension(String filename) {
      if (filename == null) {
         return null;
      } else {
         int index = filename.lastIndexOf(46);
         return index == -1 ? filename : filename.substring(0, index);
      }
   }
}
