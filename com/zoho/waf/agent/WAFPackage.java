package com.zoho.waf.agent;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public interface WAFPackage {
   String NAME = "NAME";
   String VERSION = "VERSION";
   String CHECKSUM = "CHECKSUM";

   String getName();

   String getVersion();

   String getChecksum();

   default DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      data.put("NAME", this.getName());
      if (this.getVersion() != null) {
         data.put("VERSION", this.getVersion());
      }

      if (this.getChecksum() != null) {
         data.put("CHECKSUM", this.getChecksum());
      }

      return data;
   }
}
