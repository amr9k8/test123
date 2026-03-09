package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public class WAFJavaInstrument implements Cloneable {
   private String name;
   private WAFJavaInstrument.LOCATION location = WAFJavaInstrument.LOCATION.START;
   private List<WAFJavaInterceptor> interceptors;

   public WAFJavaInstrument(DataFormat data) {
      this.name = data.getString("INSTRUMENT_NAME");
      String locationAsString = data.getString("LOCATION");
      if (locationAsString != null) {
         this.location = WAFJavaInstrument.LOCATION.valueOf(StringUtil.toUpperCase(locationAsString));
      }

      Collection<DataFormat> interceptorDataList = data.getAllChildAsFormat("INTERCEPTOR");
      if (interceptorDataList != null) {
         this.interceptors = new ArrayList<>();

         for (DataFormat interceptorData : interceptorDataList) {
            WAFJavaInterceptor callable = new WAFJavaInterceptor(interceptorData);
            this.interceptors.add(callable);
         }
      }
   }

   public String getName() {
      return this.name;
   }

   public WAFJavaInstrument.LOCATION getLocation() {
      return this.location;
   }

   public List<WAFJavaInterceptor> getJavaInterceptors() {
      return this.interceptors;
   }

   protected WAFJavaInstrument clone() throws CloneNotSupportedException {
      return (WAFJavaInstrument)super.clone();
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = formatter.newInstance();
      if (this.getName() != null) {
         ro.put("INSTRUMENT_NAME", this.getName());
      }

      if (this.getJavaInterceptors() != null) {
         ro.putChildViaFormat("INTERCEPTOR", this.getJavaInterceptors().stream().map(interceptor -> {
            return interceptor.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (this.getLocation() != null) {
         ro.put("LOCATION", this.getLocation().ordinal());
      }

      return ro;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected Object clone() throws CloneNotSupportedException {
      return this.clone();
   }

   public static enum LOCATION {
      START,
      END,
      THROW,
      RETURN;

      // $VF: synthetic method
      private static WAFJavaInstrument.LOCATION[] $values() {
         return new WAFJavaInstrument.LOCATION[]{START, END, THROW, RETURN};
      }
   }
}
