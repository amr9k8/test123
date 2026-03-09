package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.util.format.DataFormat;

public class WAFJavaStaticBlock extends WAFJavaExecutableBlock implements com.zoho.waf.instrumentation.config.WAFJavaStaticBlock {
   public WAFJavaStaticBlock(DataFormat data) {
      super(data);
   }
}
