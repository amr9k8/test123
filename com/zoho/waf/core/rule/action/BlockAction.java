package com.zoho.waf.core.rule.action;

import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.action.error.ActionErrorCode;
import com.zoho.waf.core.rule.action.error.ActionException;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BlockAction extends ThrowAction {
   private static final Logger LOGGER = Logger.getLogger(BlockAction.class.getName());
   private static final String BLOCK_MODE_STRING = "BLOCK_MODE";
   private static final String ACTIVATION_DELAY = "ACTIVATION_DELAY";
   private static final String ACTIVATION_DELAY_EXPIRY = "ACTIVATION_DELAY_EXPIRY";
   private static final String ACTIVATION_DELAY_START_TIME = "ACTIVATION_DELAY_START_TIME";
   private final BlockAction.BLOCK_MODE blockMode;
   private int activationDelay = -1;
   private long activationDelayExpiry = -1L;
   private long activationDelayStartTime = -1L;
   private boolean isActivated;

   public BlockAction(DataFormat ro) throws ActionException {
      super(ro);
      this.matchCriteria = true;
      String blockModeAsString = ro.getString("BLOCK_MODE");
      if (blockModeAsString != null) {
         this.blockMode = BlockAction.BLOCK_MODE.valueOf(StringUtil.toUpperCase(blockModeAsString));
      } else {
         this.blockMode = BlockAction.BLOCK_MODE.ACTIVE;
      }

      if (this.blockMode == BlockAction.BLOCK_MODE.ACTIVE) {
         this.activationDelay = WAFCommonUtil.toInt(ro.get("ACTIVATION_DELAY"));
         if (this.activationDelay != -1) {
            this.activationDelayExpiry = WAFCommonUtil.toLong(ro.get("ACTIVATION_DELAY_EXPIRY"));
            if (this.activationDelayExpiry == -1L) {
               LOGGER.log(
                  Level.SEVERE,
                  "Invalid or No activation delay expiry provided, it is mandatory to configure when activation delay configured. Action Name: {0}, Activation Delay: {1}",
                  new Object[]{this.getName(), this.getActivationDelay()}
               );
               throw new ActionException(ActionErrorCode.INVALID_ACTIVATION_DELAY);
            }

            this.activationDelayStartTime = WAFCommonUtil.toLong(ro.get("ACTIVATION_DELAY_START_TIME"));
            if (this.activationDelayStartTime == -1L) {
               this.activationDelayStartTime = System.currentTimeMillis();
            }

            this.isActivated = this.isActivationDelayExpired(System.currentTimeMillis()) || this.isActivationDelayExceeded(System.currentTimeMillis());
         } else {
            this.isActivated = true;
         }
      }
   }

   @Override
   public Action.ACTION_TYPE getType() {
      return Action.ACTION_TYPE.BLOCK;
   }

   public BlockAction.BLOCK_MODE getBlockMode() {
      return this.blockMode;
   }

   public int getActivationDelay() {
      return this.activationDelay;
   }

   public long getActivationDelayExpiry() {
      return this.activationDelayExpiry;
   }

   public boolean isActiveMode() {
      if (this.getBlockMode() == BlockAction.BLOCK_MODE.ACTIVE) {
         if (this.isActivated) {
            return true;
         }

         if (this.getActivationDelay() != -1) {
            long currentTimeMillies = System.currentTimeMillis();
            if (this.isActivationDelayExpired(currentTimeMillies)) {
               this.isActivated = true;
               LOGGER.log(
                  Level.INFO,
                  "Active mode is activated as delay expired. Action Name: {0}, Expiry: {1}, Activated Time: {2}",
                  new Object[]{this.getName(), this.getActivationDelayExpiry(), currentTimeMillies}
               );
               return this.isActivated;
            }

            if (this.isActivationDelayExceeded(currentTimeMillies)) {
               LOGGER.log(
                  Level.INFO,
                  "Active mode is activated as delay exceeded. Action Name: {0}, Start Time: {1}, Delay: {2}, Activated Time: {3}",
                  new Object[]{this.getName(), this.activationDelayStartTime, this.getActivationDelay(), currentTimeMillies}
               );
               this.isActivated = true;
               return this.isActivated;
            }
         }
      }

      return false;
   }

   private boolean isActivationDelayExceeded(long currentTimeMillies) {
      return currentTimeMillies > this.activationDelayStartTime + this.getActivationDelay();
   }

   private boolean isActivationDelayExpired(long currentTimeMillies) {
      return currentTimeMillies >= this.getActivationDelayExpiry();
   }

   @Override
   public void doAction(Object input, Rule rule, ValidationResult result) throws ValidationException {
      if (this.isActiveMode()) {
         super.doAction(input, rule, result);
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getBlockMode() != BlockAction.BLOCK_MODE.ACTIVE) {
         data.put("BLOCK_MODE", this.getBlockMode());
      }

      if (this.getActivationDelay() != -1) {
         data.put("ACTIVATION_DELAY", this.getActivationDelay());
      }

      if (this.getActivationDelayExpiry() != -1L) {
         data.put("ACTIVATION_DELAY_EXPIRY", this.getActivationDelayExpiry());
      }

      if (this.activationDelayStartTime != -1L) {
         data.put("ACTIVATION_DELAY_START_TIME", this.activationDelayStartTime);
      }

      return data;
   }

   private static enum BLOCK_MODE {
      ACTIVE,
      PASSIVE;

      // $VF: synthetic method
      private static BlockAction.BLOCK_MODE[] $values() {
         return new BlockAction.BLOCK_MODE[]{ACTIVE, PASSIVE};
      }
   }
}
