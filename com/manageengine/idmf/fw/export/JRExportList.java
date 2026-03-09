package com.manageengine.idmf.fw.export;

import java.io.File;
import java.util.ArrayList;
import net.sf.jasperreports.engine.util.JRLoader;

public class JRExportList extends ArrayList {
   @Override
   public Object get(int index) {
      Object obj = super.get(index);
      if (obj instanceof String) {
         try {
            File jrFile = new File((String)obj);
            return JRLoader.loadObject(jrFile);
         } catch (Exception var4) {
            var4.printStackTrace();
         }
      }

      return obj;
   }

   public void deleteJRFiles() {
      for (Object obj : this) {
         if (obj instanceof String) {
         }
      }
   }
}
