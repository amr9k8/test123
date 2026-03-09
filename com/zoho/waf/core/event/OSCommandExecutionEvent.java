package com.zoho.waf.core.event;

import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class OSCommandExecutionEvent extends CallEvent {
   private String command;

   public OSCommandExecutionEvent(String name, Attack attack, String command, String commandExecutionError) {
      super(WAFOrgEvent.EVENT_TYPE.API_OS_COMMAND_EXECUTION, name, attack, commandExecutionError);
      this.command = command;
   }

   public OSCommandExecutionEvent(String name, Attack attack, String command, CallEvent.CALL_STATUS callStatus) {
      super(WAFOrgEvent.EVENT_TYPE.API_OS_COMMAND_EXECUTION, name, attack, callStatus);
      this.command = command;
   }

   public OSCommandExecutionEvent(DataFormat data) {
      super(data);
      this.command = data.getString(EventConstant.EventField.OS_COMMAND.getName());
   }

   public String getCommand() {
      return this.command;
   }

   @Override
   public void resolveAttackType() {
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getCommand() != null) {
         data.put(EventConstant.EventField.OS_COMMAND.getName(), this.getCommand());
      }

      return data;
   }
}
