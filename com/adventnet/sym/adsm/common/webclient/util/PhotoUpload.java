package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import java.io.File;
import java.util.logging.Logger;

public class PhotoUpload {
   public static String photoPath = "..\\\\webapps\\\\adssp\\\\temp\\\\photos\\\\";
   public static String photoFormat = ".jpeg";
   private static Logger logger = Logger.getLogger(PhotoUpload.class.getName());

   public static NativeError createPhoto(String objGuid, String dn, String domainName, Long loginId, String photoAttrib) throws Exception {
      NativeError errHdlr = new NativeError();

      try {
         File path = new File(photoPath);
         if (!path.exists()) {
            path.mkdirs();
         }

         path = new File(photoPath + objGuid + photoFormat);
         if (path.exists()) {
            path.delete();
         }

         errHdlr = ADHandler.getUserPhoto(dn, objGuid, photoAttrib, domainName, loginId);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return errHdlr;
   }
}
