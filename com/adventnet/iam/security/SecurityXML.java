package com.adventnet.iam.security;

import com.zoho.security.util.CommonUtil;
import com.zoho.security.util.HashUtil;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SecurityXML {
   private static final Logger LOGGER = Logger.getLogger(SecurityXML.class.getName());
   private static final String PATH = "PATH";
   private static final String HASH = "HASH";
   private String fileName = null;
   private String path = null;
   private File file = null;
   private String hash = null;

   public SecurityXML(String fileName, File file) {
      this.fileName = fileName;
      this.file = file;
      String fileContent = null;

      try {
         this.path = file.getCanonicalPath();
         fileContent = CommonUtil.convertFileToString(file);
         this.hash = HashUtil.SHA512(fileContent);
      } catch (IOException var5) {
         LOGGER.log(Level.WARNING, "Exception while calculating hash value for File : {0}, Exception : {1}", new Object[]{fileName, var5.getMessage()});
      }
   }

   public String getFileName() {
      return this.fileName;
   }

   public String getHash() {
      return this.hash;
   }

   public File getFile() {
      return this.file;
   }

   public JSONObject toJSONObject() {
      JSONObject object = new JSONObject();
      object.put("PATH", this.path);
      object.put("HASH", this.hash);
      return object;
   }
}
