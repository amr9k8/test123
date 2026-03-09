package com.manageengine.ads.fw.incident.imworkflow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IMExecuteTemplateAction implements Runnable {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private Long executionId = null;
   private Boolean isCompleted;
   private boolean isInterrupted;
   private Long currentBlockId;
   private HashMap inputDetails;
   private IMDataTemplate imDataTemplate;
   private Long resumedBlockId;

   public IMExecuteTemplateAction(Long templateId, Long executionId, HashMap inputDetails) {
      this.executionId = executionId;
      this.isCompleted = false;
      this.isInterrupted = false;
      this.inputDetails = inputDetails;
      this.imDataTemplate = new IMDataTemplate();
      this.imDataTemplate.init(templateId);
   }

   public IMExecuteTemplateAction(Long resumedBlockId, Long templateId, Long executionId, HashMap inputDetails) {
      this(templateId, executionId, inputDetails);
      this.resumedBlockId = resumedBlockId;
   }

   @Override
   public void run() {
      ArrayList<IMDLink> imDataLinkList = this.imDataTemplate.getDLinkList();
      ArrayList<IMDBlock> imDataBlockList = this.imDataTemplate.getDBlockList();
      IMDBlock imDBlock = IMUtil.getFirstBlockForExecution(imDataBlockList, imDataLinkList);
      if (this.resumedBlockId != null) {
         imDBlock = IMUtil.getDataBlock(this.resumedBlockId, imDataBlockList);
      }

      String prevBlockName = null;
      Properties statusProps = new Properties();
      String status = new String();
      String statusMessage = new String("ads.incident_workflow.exec_status.completed_successfully");
      int completionStatus = 2;
      Properties sharedProps = new Properties();

      while (!this.isCompleted) {
         if (this.isInterrupted) {
            completionStatus = 6;
            statusMessage = new String("ads.incident_workflow.exec_status.interrupted");
            break;
         }

         Boolean isDecision = false;
         this.currentBlockId = imDBlock.getDBlockId();

         try {
            HashMap inputJson = new HashMap();
            if (this.inputDetails.containsKey(this.currentBlockId.toString())) {
               inputJson = (HashMap)this.inputDetails.get(this.currentBlockId.toString());
            }

            if (this.isDecisionBlock(imDBlock)) {
               inputJson.put("prevBlockName", prevBlockName);
               inputJson.put("executionId", this.executionId);
               String statusInternal = statusProps.get("statusInternal") != null ? (String)statusProps.get("statusInternal") : status;
               inputJson.put("statusInternal", statusInternal);
               inputJson.put("status", status);
               isDecision = true;
            }

            inputJson.put("sharedProps", sharedProps);
            statusProps = imDBlock.executeBlock(this.executionId, inputJson, this.imDataTemplate.getCreatedBy());
            if (inputJson.get("sharedProps") != null) {
               sharedProps = (Properties)inputJson.get("sharedProps");
            }

            if (statusProps.get("status") != null) {
               status = statusProps.getProperty("status");
               if (status.equalsIgnoreCase("false")) {
                  completionStatus = 5;
               } else if (status.equalsIgnoreCase("scheduled")) {
                  completionStatus = 7;
                  statusMessage = "ads.incident_workflow.exec_status.scheduled";
                  break;
               }
            } else {
               status = "false";
               completionStatus = 5;
            }

            if (statusProps.get("statusInternal") != null) {
               status = (String)statusProps.get("statusInternal");
            }

            LOGGER.log(Level.FINE, "Previous block :: " + this.currentBlockId + ", status :: " + status);
            prevBlockName = imDBlock.getDBlockName();
            imDBlock = this.getNextBlockForExecution(this.currentBlockId, status, isDecision, imDataBlockList, imDataLinkList);
            if (imDBlock == null && !this.isCompleted) {
               completionStatus = 3;
               this.isCompleted = true;
            }
         } catch (Exception var13) {
            LOGGER.log(Level.INFO, "", (Throwable)var13);
            completionStatus = 0;
            statusMessage = var13.getMessage();
         }
      }

      IMUtil.auditExecutionCompleted(this.executionId, completionStatus, statusMessage);
      IMExecutionHandler.getInstance().removeTask(this.imDataTemplate.getTemplateId(), this.executionId);
   }

   private IMDBlock getNextBlockForExecution(
      Long currentBlockId, String status, Boolean isDecision, ArrayList<IMDBlock> imDataBlockList, ArrayList<IMDLink> imDataLinkList
   ) throws Exception {
      Long blockId = null;
      Boolean destBlockFound = false;
      Boolean blockFound = false;

      for (IMDLink imDLink : imDataLinkList) {
         Long sourceBlockId = imDLink.getSourceBlockId();
         if (sourceBlockId.equals(currentBlockId) && status.equalsIgnoreCase(imDLink.getCondition())) {
            blockId = imDLink.getDestinationBlockId();
            blockFound = true;
            break;
         }

         if (sourceBlockId.equals(currentBlockId)) {
            blockId = imDLink.getDestinationBlockId();
            destBlockFound = true;
         }
      }

      if (blockId != null) {
         LOGGER.log(Level.FINE, "Next block :: " + blockId);

         for (IMDBlock imDBlock : imDataBlockList) {
            Long dBlockId = imDBlock.getDBlockId();
            if (blockId.equals(dBlockId)) {
               if (!blockFound && (!destBlockFound || !this.canExecuteDestBlock(imDBlock))) {
                  this.isCompleted = true;
                  return null;
               }

               return imDBlock;
            }
         }
      }

      LOGGER.log(Level.FINE, "No linked block");
      this.isCompleted = true;
      return null;
   }

   private Boolean isDecisionBlock(IMDBlock imDBlock) throws Exception {
      JSONObject block = IMCacheManager.getInstance().getBlock(imDBlock.getBlockId());
      return block.optBoolean("IS_DECISION", false);
   }

   private Boolean canExecuteDestBlock(IMDBlock imDBlock) throws Exception {
      JSONObject block = IMCacheManager.getInstance().getBlock(imDBlock.getBlockId());
      if (block.optBoolean("IS_DECISION", false)) {
         Object blockDecision = IMUtil.imWFInterface.implementProductCustomExecutionLogic("canExecuteDestBlock", block);
         return blockDecision != null ? (Boolean)blockDecision : true;
      } else {
         return false;
      }
   }

   public Boolean getIsCompleted() {
      return this.isCompleted;
   }

   public void interruptExecution() {
      LOGGER.log(Level.FINE, "Interrupt execution called");
      this.isInterrupted = true;
   }
}
