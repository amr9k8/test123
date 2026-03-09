package com.adventnet.iam.security;

import com.zoho.security.util.TikaUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.apache.tika.mime.MimeType;
import org.apache.tika.mime.MimeTypeException;
import org.w3c.dom.Element;

public class FileTypeRule {
   private static final Logger LOGGER = Logger.getLogger(FileTypeRule.class.getName());
   private static final Pattern TIKA_SUPPORTED_TYPES_PATTERN = Pattern.compile(
      "application|text|image|audio|video|model|chemical|message|multipart|x-conference"
   );
   private final String name;
   private List<String> fileTypes;
   private List<String> types;
   private List<FileTypeRule> fileTypeRules;
   private List<String> fileTypeNames;

   protected FileTypeRule(Element fileTypeElement) throws RuntimeException {
      this.name = fileTypeElement.getAttribute("name");

      try {
         for (Element typeElement : RuleSetParser.getChildNodesByTagName(fileTypeElement, "type")) {
            this.addFileType(typeElement.getTextContent());
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Invalid configuration at the <file-type> rule. Name: {0}", new Object[]{this.name});
         throw var4;
      }

      for (Element nameElement : RuleSetParser.getChildNodesByTagName(fileTypeElement, "name")) {
         this.addFileTypeName(nameElement.getTextContent());
      }
   }

   private void addFileType(String type) throws RuntimeException {
      if (SecurityUtil.isValid(type)) {
         if (type.contains("/")) {
            try {
               MimeType mimeType = TikaUtil.getMimeTypeDetector().getRegisteredMimeType(type);
               if (mimeType == null) {
                  throw new RuntimeException("The type '" + type + "' is not supported.");
               }

               this.fileTypes = (List<String>)(this.fileTypes == null ? new ArrayList<>() : this.fileTypes);
               this.fileTypes.add(mimeType.getType().toString());
            } catch (MimeTypeException var3) {
               throw new RuntimeException("Invalid characters present in the type '" + type + "'.");
            }
         } else {
            if (!TIKA_SUPPORTED_TYPES_PATTERN.matcher(type).matches()) {
               throw new RuntimeException("The type '" + type + "' is not supported.");
            }

            this.types = (List<String>)(this.types == null ? new ArrayList<>() : this.types);
            this.types.add(type);
         }
      }
   }

   private void addFileTypeName(String filetTypeRuleName) {
      if (SecurityUtil.isValid(filetTypeRuleName)) {
         this.fileTypeNames = (List<String>)(this.fileTypeNames == null ? new ArrayList<>() : this.fileTypeNames);
         this.fileTypeNames.add(filetTypeRuleName);
      }
   }

   protected void addFileTypeRule(FileTypeRule fileTypeRule) {
      if (fileTypeRule != null) {
         this.fileTypeRules = (List<FileTypeRule>)(this.fileTypeRules == null ? new ArrayList<>() : this.fileTypeRules);
         this.fileTypeRules.add(fileTypeRule);
      }
   }

   public boolean contains(String fileType) {
      if (!SecurityUtil.isValid(fileType)) {
         return false;
      } else if (this.fileTypes != null && this.fileTypes.contains(fileType)) {
         return true;
      } else {
         if (this.types != null) {
            for (String mainType : this.types) {
               if (fileType.startsWith(mainType)) {
                  return true;
               }
            }
         }

         if (this.fileTypeRules != null) {
            for (FileTypeRule fileTypeRule : this.fileTypeRules) {
               if (fileTypeRule.contains(fileType)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public String getName() {
      return this.name;
   }

   public List<String> getFileTypes() {
      return this.fileTypes;
   }

   public List<String> getTypes() {
      return this.types;
   }

   public List<FileTypeRule> getFileTypeRules() {
      return this.fileTypeRules;
   }

   protected List<String> getFileTypeNames() {
      return this.fileTypeNames;
   }
}
