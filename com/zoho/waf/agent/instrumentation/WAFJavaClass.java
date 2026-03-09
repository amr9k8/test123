package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public class WAFJavaClass implements com.zoho.waf.instrumentation.config.WAFJavaClass {
   private Class<?> clazz;
   private WAFJavaStaticBlock staticBlock;
   private List<WAFJavaConstructor> constructors;
   private List<WAFJavaMethod> methods;

   public WAFJavaClass(Class<?> clazz) {
      this.clazz = clazz;
   }

   public WAFJavaClass(DataFormat data) {
      this.clazz = WAFInstrumentUtil.classForName(data.getString("NAME"), this.getClass().getClassLoader());
      DataFormat staticBlockData = data.getFirstChildAsFormat("STATIC_BLOCK");
      if (staticBlockData != null) {
         this.staticBlock = new WAFJavaStaticBlock(staticBlockData);
      }

      Collection<DataFormat> constructorDataList = data.getAllChildAsFormat("CONSTRUCTOR");
      if (constructorDataList != null) {
         this.constructors = new ArrayList<>();

         for (DataFormat constructorData : constructorDataList) {
            WAFJavaConstructor constructor = new WAFJavaConstructor(constructorData);
            this.constructors.add(constructor);
         }
      }

      Collection<DataFormat> methodDataList = data.getAllChildAsFormat("METHOD");
      if (methodDataList != null) {
         this.methods = new ArrayList<>();

         for (DataFormat methodData : methodDataList) {
            WAFJavaMethod method = new WAFJavaMethod(methodData);
            this.methods.add(method);
         }
      }
   }

   public Class<?> getClazz() {
      return this.clazz;
   }

   public String getClassName() {
      return this.clazz.getName();
   }

   public void setStaticBlock(WAFJavaStaticBlock staticBlock) {
      this.staticBlock = staticBlock;
   }

   public WAFJavaStaticBlock getStaticBlock() {
      return this.staticBlock;
   }

   public void setConstructors(List<WAFJavaConstructor> constructors) {
      this.constructors = constructors;
   }

   public List<WAFJavaConstructor> getConstructors() {
      return this.constructors;
   }

   public void addMethod(WAFJavaMethod method) {
      if (this.methods == null) {
         this.methods = new ArrayList<>();
      }

      this.methods.add(method);
   }

   public void setMethods(List<WAFJavaMethod> methods) {
      this.methods = methods;
   }

   public List<WAFJavaMethod> getMethods() {
      return this.methods;
   }

   @Override
   public int hashCode() {
      int prime = 31;
      int result = 1;
      return 31 * result + (this.clazz == null ? 0 : this.clazz.hashCode());
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         WAFJavaClass other = (WAFJavaClass)obj;
         if (this.clazz == null) {
            if (other.clazz != null) {
               return false;
            }
         } else if (!this.clazz.equals(other.clazz)) {
            return false;
         }

         return true;
      }
   }

   public WAFJavaClass clone() throws CloneNotSupportedException {
      return (WAFJavaClass)super.clone();
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getClassName() != null) {
         data.put("NAME", this.getClassName());
      }

      if (this.getStaticBlock() != null) {
         data.putChildViaFormat("STATIC_BLOCK", this.getStaticBlock().getData(formatter));
      }

      if (this.getConstructors() != null) {
         data.putChildViaFormat("CONSTRUCTOR", this.getConstructors().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (this.getMethods() != null) {
         data.putChildViaFormat("METHOD", this.getMethods().stream().map(res -> {
            return res.getData(formatter);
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
   public com.zoho.waf.instrumentation.config.WAFJavaClass clone() throws CloneNotSupportedException {
      return this.clone();
   }

   // $VF: synthetic method
   // $VF: bridge method
   public com.zoho.waf.instrumentation.config.WAFJavaStaticBlock getStaticBlock() {
      return this.getStaticBlock();
   }
}
