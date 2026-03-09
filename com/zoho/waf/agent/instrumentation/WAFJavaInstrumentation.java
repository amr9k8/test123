package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.instrumentation.WAFInstrument.InstrumentType;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class WAFJavaInstrumentation {
   private InstrumentType instrumentType = InstrumentType.BYTE;
   private List<WAFJavaClass> instrumentClasses;

   public WAFJavaInstrumentation(DataFormat data) {
      String instrumentTypeAsString = data.getString("TYPE");
      if (instrumentTypeAsString != null) {
         this.instrumentType = InstrumentType.valueOf(StringUtil.toUpperCase(instrumentTypeAsString));
      }

      Collection<DataFormat> instrumentClassDataList = data.getAllChildAsFormat("CLASS");
      if (instrumentClassDataList != null) {
         this.instrumentClasses = new ArrayList<>();

         for (DataFormat instrumentClassData : instrumentClassDataList) {
            WAFJavaClass wafClass = new WAFJavaClass(instrumentClassData);
            this.instrumentClasses.add(wafClass);
         }
      }
   }

   public InstrumentType getInstrumentType() {
      return this.instrumentType;
   }

   public List<WAFJavaClass> getInstrumentClasses() {
      return this.instrumentClasses;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getInstrumentType() != null) {
         data.put("TYPE", this.getInstrumentType().ordinal());
      }

      if (this.getInstrumentClasses() != null) {
         Collection<DataFormat> instrumentClassROs = new ArrayList<>();

         for (WAFJavaClass wafClass : this.getInstrumentClasses()) {
            instrumentClassROs.add(wafClass.getData(formatter));
         }

         data.putChildViaFormat("CLASS", instrumentClassROs);
      }

      return data;
   }
}
