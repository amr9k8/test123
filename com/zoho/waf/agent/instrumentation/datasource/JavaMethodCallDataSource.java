package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.instrumentation.config.datasource.JavaMethodCallDataSource.METHOD_TYPE;
import com.zoho.waf.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class JavaMethodCallDataSource extends JavaClassDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaMethodCallDataSource {
   private String methodName;
   private String signature;
   private METHOD_TYPE methodType;

   public JavaMethodCallDataSource(Class<?> ownerClass, String methodNameWithSig) {
      this(ownerClass, methodNameWithSig, METHOD_TYPE.NORMAL);
   }

   public JavaMethodCallDataSource(Class<?> ownerClass, String methodNameWithSig, METHOD_TYPE methodType) {
      super(ownerClass);
      this.methodName = WAFInstrumentUtil.getMethodName(methodNameWithSig);
      this.signature = com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil.getSignature(methodNameWithSig);
      this.methodType = methodType;
   }

   public JavaMethodCallDataSource(Class<?> ownerClass, String methodNameWithSig, Class<?> type) {
      this(ownerClass, methodNameWithSig, METHOD_TYPE.NORMAL, type);
   }

   public JavaMethodCallDataSource(Class<?> ownerClass, String methodNameWithSig, METHOD_TYPE methodType, Class<?> type) {
      super(ownerClass, type);
      this.methodName = WAFInstrumentUtil.getMethodName(methodNameWithSig);
      this.signature = com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil.getSignature(methodNameWithSig);
      this.methodType = methodType;
   }

   public JavaMethodCallDataSource(DataFormat data) {
      super(data);
      String methodNameWithSig = data.getString("METHOD");
      if (methodNameWithSig != null) {
         this.methodName = WAFInstrumentUtil.getMethodName(methodNameWithSig);
         this.signature = com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil.getSignature(methodNameWithSig);
      } else {
         this.methodName = data.getString("METHOD_NAME");
         this.signature = com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil.getSignature(data.getString("SIGNATURE"));
      }

      this.methodType = this.toMethodType(data.getString("METHOD_TYPE"));
   }

   private METHOD_TYPE toMethodType(String methodType) {
      return methodType == null ? METHOD_TYPE.NORMAL : METHOD_TYPE.valueOf(StringUtil.toUpperCase(methodType));
   }

   public String getMethodName() {
      return this.methodName;
   }

   public String getSignature() {
      return this.signature;
   }

   public METHOD_TYPE getMethodInvokeType() {
      return this.methodType;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getMethodName() != null) {
         ro.put("METHOD_NAME", this.getMethodName());
      }

      if (this.getSignature() != null) {
         ro.put("SIGNATURE", this.getSignature());
      }

      if (this.getMethodInvokeType() != null && this.getMethodInvokeType() != METHOD_TYPE.NORMAL) {
         ro.put("METHOD_TYPE", this.getMethodInvokeType().name());
      }

      return ro;
   }
}
