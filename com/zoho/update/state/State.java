package com.zoho.update.state;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.installer.UpdateManager;
import java.io.Serializable;

public class State implements Serializable {
   private static final long serialVersionUID = 1L;
   private String name;
   private String description;
   private String stateValue;
   private StackTraceElement[] stackTrace;
   private State.MigrationState migrationState;
   private String currentPrePostclass;

   State(String name, String stateValue, String description, StackTraceElement[] element) {
      this.name = name;
      this.description = description;
      this.stateValue = stateValue;
      this.stackTrace = element;
      this.currentPrePostclass = UpdateManager.getUpdateState().getCurrentPrePostClassInProgress() != null
         ? UpdateManager.getUpdateState().getCurrentPrePostClassInProgress()
         : UpdateManagerUtil.getXmlData().getCustomPatchValidator().getValidatorClass();
      this.migrationState = this.getMigrationState(UpdateManagerUtil.getState());
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   public String getStateValue() {
      return this.stateValue;
   }

   public StackTraceElement[] getStackTrace() {
      return this.stackTrace;
   }

   public String getCurrentPrePostclass() {
      return this.currentPrePostclass;
   }

   public State.MigrationState getMigrationState() {
      return this.migrationState;
   }

   private State.MigrationState getMigrationState(int state) {
      if (state == 16) {
         return State.MigrationState.INSTALL;
      } else {
         return state == 17 ? State.MigrationState.REVERT : State.MigrationState.PATCHVALIDATION;
      }
   }

   private static enum MigrationState {
      PATCHVALIDATION,
      INSTALL,
      REVERT;
   }
}
