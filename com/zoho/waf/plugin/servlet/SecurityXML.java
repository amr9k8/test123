package com.zoho.waf.plugin.servlet;

import com.zoho.waf.util.HashUtil;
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

      try {
         this.path = file.getCanonicalPath();
         this.hash = HashUtil.getHash(file, HashUtil.HashType.SHA512);
      } catch (IOException var4) {
         LOGGER.log(Level.WARNING, "Exception while calculating hash value for File : {0}, Exception : {1}", new Object[]{fileName, var4.getMessage()});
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
