package com.zoho.security.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.tika.Tika;
import org.apache.tika.mime.MimeType;
import org.apache.tika.mime.MimeTypeException;
import org.apache.tika.mime.MimeTypes;

public class TikaUtil {
   private static final Pattern TIKA_SUPPORTED_TYPES_PATTERN = Pattern.compile(
      "application|text|image|audio|video|model|chemical|message|multipart|x-conference"
   );
   private static final Tika TIKA = new Tika(MimeTypes.getDefaultMimeTypes());
   private static Map<String, MimeType> extension_vs_contentType_map;

   public static Tika getTikaInstance() {
      return TIKA;
   }

   public static MimeTypes getMimeTypeDetector() {
      return (MimeTypes)TIKA.getDetector();
   }

   public static List<MimeType> getSupportedContentTypes() {
      List<MimeType> contentTypes = new ArrayList<>();

      for (MimeType mimeType : getMimeTypeDetector().getTypes().values()) {
         if (isValidContentType(mimeType)) {
            contentTypes.add(mimeType);
         }
      }

      return contentTypes;
   }

   private static boolean isValidContentType(MimeType mimeType) {
      return mimeType.hasMagic() || mimeType.hasExtension() || mimeType.hasRootXML();
   }

   public static boolean isValidContentType(String contentType) {
      try {
         MimeType mimeType = getMimeTypeDetector().getRegisteredMimeType(contentType);
         return mimeType != null && isValidContentType(mimeType);
      } catch (MimeTypeException var2) {
         return false;
      }
   }

   public static boolean isValidType(String type) {
      return TIKA_SUPPORTED_TYPES_PATTERN.matcher(type).matches();
   }

   public static List<String> getExtensionsByContentType(String contentType) {
      try {
         MimeType mimeType = getMimeTypeDetector().getRegisteredMimeType(contentType);
         if (mimeType != null && mimeType.hasExtension()) {
            return mimeType.getExtensions();
         }
      } catch (MimeTypeException var2) {
      }

      return null;
   }

   public static MimeType getContentTypeByExtension(String extension) {
      if (extension_vs_contentType_map == null) {
         createExtensionVsContentTypeMap();
      }

      return extension_vs_contentType_map.get(extension);
   }

   private static synchronized void createExtensionVsContentTypeMap() {
      if (extension_vs_contentType_map == null) {
         Map<String, MimeType> extensionVsContentType = new HashMap<>();

         for (MimeType contentType : getSupportedContentTypes()) {
            if (contentType.hasExtension()) {
               for (String extension : contentType.getExtensions()) {
                  extensionVsContentType.put(extension, contentType);
               }
            }
         }

         extension_vs_contentType_map = extensionVsContentType;
      }
   }
}
