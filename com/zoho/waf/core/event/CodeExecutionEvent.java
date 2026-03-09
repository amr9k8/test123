package com.zoho.waf.core.event;

import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class CodeExecutionEvent extends CallEvent {
   private String code;

   public CodeExecutionEvent(String name, Attack attack, String code, String callError) {
      super(WAFOrgEvent.EVENT_TYPE.API_CODE_EXECUTION, name, attack, callError);
      this.code = code;
   }

   public CodeExecutionEvent(String name, Attack attack, String code, CallEvent.CALL_STATUS callStatus) {
      super(WAFOrgEvent.EVENT_TYPE.API_CODE_EXECUTION, name, attack, callStatus);
      this.code = code;
   }

   public CodeExecutionEvent(DataFormat data) {
      super(data);
      this.code = data.getString(EventConstant.EventField.CODE.getName());
   }

   public String getExpression() {
      return this.code;
   }

   @Override
   public void resolveAttackType() {
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getExpression() != null) {
         data.put(EventConstant.EventField.CODE.getName(), this.getExpression());
      }

      return data;
   }
}
