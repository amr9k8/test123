package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public abstract class WAFJavaExecutableBlock implements com.zoho.waf.instrumentation.config.WAFJavaExecutableBlock {
   protected List<WAFJavaInstrument> javaInstruments;
   private List<WAFJavaInterceptor> startInterceptors;
   private List<WAFJavaInterceptor> endInterceptors;
   private List<WAFJavaInterceptor> throwInterceptors;

   public WAFJavaExecutableBlock() {
   }

   public WAFJavaExecutableBlock(DataFormat data) {
      Collection<DataFormat> representationObjects = data.getAllChildAsFormat("INSTRUMENT");
      if (representationObjects != null) {
         this.javaInstruments = representationObjects.stream().map(WAFJavaInstrument::new).collect(Collectors.toList());
         this.init(this.javaInstruments);
      }
   }

   protected void init(List<WAFJavaInstrument> wafInstruments) {
      this.startInterceptors = this.getJavaInterceptors(wafInstruments, WAFJavaInstrument.LOCATION.START);
      this.endInterceptors = this.getJavaInterceptors(wafInstruments, WAFJavaInstrument.LOCATION.END);
      this.throwInterceptors = this.getJavaInterceptors(wafInstruments, WAFJavaInstrument.LOCATION.THROW);
   }

   public void setWAFInstruments(List<WAFJavaInstrument> wafInstruments) {
      this.javaInstruments = wafInstruments;
   }

   public List<WAFJavaInstrument> getJavaInstruments() {
      return this.javaInstruments;
   }

   public List<WAFJavaInterceptor> getStartInterceptors() {
      return this.startInterceptors;
   }

   public List<WAFJavaInterceptor> getEndInterceptors() {
      return this.endInterceptors;
   }

   public List<WAFJavaInterceptor> getThrowInterceptors() {
      return this.throwInterceptors;
   }

   public WAFJavaExecutableBlock clone() throws CloneNotSupportedException {
      return (WAFJavaExecutableBlock)super.clone();
   }

   protected List<WAFJavaInterceptor> getJavaInterceptors(List<WAFJavaInstrument> javaInstruments, WAFJavaInstrument.LOCATION location) {
      List<WAFJavaInterceptor> interceptor = javaInstruments.stream().filter(wafInst -> {
         return wafInst.getLocation() == location;
      }).map(wafInst -> {
         return wafInst.getJavaInterceptors();
      }).flatMap(Collection::stream).collect(Collectors.toList());
      return interceptor.isEmpty() ? null : interceptor;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getJavaInstruments() != null) {
         data.putChildViaFormat("INSTRUMENT", this.getJavaInstruments().stream().map(javaInst -> {
            return javaInst.getData(formatter);
         }).collect(Collectors.toList()));
      }

      return data;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object clone() throws CloneNotSupportedException {
      return this.clone();
   }

   // $VF: synthetic method
   // $VF: bridge method
   public com.zoho.waf.instrumentation.config.WAFJavaExecutableBlock clone() throws CloneNotSupportedException {
      return this.clone();
   }
}
