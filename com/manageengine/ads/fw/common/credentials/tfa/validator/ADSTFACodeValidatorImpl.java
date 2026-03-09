package com.manageengine.ads.fw.common.credentials.tfa.validator;

import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialConsumerInterface;
import com.manageengine.ads.fw.common.credentials.interfaces.CredentialExecutionInterface;
import com.manageengine.ads.fw.common.credentials.tfa.ADSCredentialTFAConstants;
import com.manageengine.ads.fw.common.credentials.tfa.ADSCredentialTFAHandler;
import com.manageengine.ads.fw.common.credentials.tfa.ADSCredentialTFAType;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import org.json.JSONObject;

public class ADSTFACodeValidatorImpl extends ADSTFABaseValidatorImpl {
   @Override
   public Long processTFARequestForCredential(ADSCredentialTFAType tfaType, JSONObject request, String consumerName) throws Exception {
      CredentialConsumerInterface moduleCredentialImpl = CredentialHandler.getConsumerImpl(consumerName);
      Object tfaExecutionObject = moduleCredentialImpl.getTFARequestDetails(request);
      CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
         .getImpl("CREDENTIAL_EXECUTION_IMPL");
      HttpUtil.HttpResult response = credentialExecutionInterface.executeCredentialTFARequest(tfaExecutionObject, request);
      if (response.isSuccess()) {
         JSONObject phaseObject = tfaType.getParsedPhaseExpression().getJSONObject(ADSCredentialTFAConstants.ADSTFAPhase.TFA_REQUEST.getPhaseTypeName());
         ADSCredentialTFAHandler.checkForError(response.getContentAsJSONObject());
         ADSCredentialTFAHandler.processServerResponse(response.getContentAsJSONObject(), phaseObject, request);
         ADSCredentialTFAHandler.clearSecureKeys(request);
         return ADSCredentialTFAHandler.createTFABuffer(request);
      } else {
         return -1L;
      }
   }

   @Override
   public JSONObject validateTFAResponse(
      ADSCredentialTFAType tfaType, JSONObject request, Long bufferId, String clientIdentifierExpression, String consumerName
   ) throws Exception {
      JSONObject tfaBufferObject = ADSCredentialTFAHandler.getTFABuffer(bufferId);
      if (!tfaBufferObject.has("TFA_PROPS")) {
         return null;
      } else {
         JSONObject tfaObject = new JSONObject(tfaBufferObject.getString("TFA_PROPS"));
         JSONUtil.mergeJSON(tfaObject, request, Boolean.FALSE);
         CredentialConsumerInterface moduleCredentialImpl = CredentialHandler.getConsumerImpl(consumerName);
         Object tfaExecutionObject = moduleCredentialImpl.getTFAExchangeRequestDetails(tfaObject);
         CredentialExecutionInterface credentialExecutionInterface = (CredentialExecutionInterface)ObjectFactory.getInstance()
            .getImpl("CREDENTIAL_EXECUTION_IMPL");
         HttpUtil.HttpResult response = credentialExecutionInterface.validateTFAResponseForCredential(tfaExecutionObject, request);
         if (response.isSuccess()) {
            tfaObject.put("IS_SUCCESS", Boolean.TRUE);
            ADSCredentialTFAHandler.checkForError(response.getContentAsJSONObject(), bufferId);
            JSONObject phaseObject = tfaType.getParsedPhaseExpression().getJSONObject(ADSCredentialTFAConstants.ADSTFAPhase.TFA_RESPONSE.getPhaseTypeName());
            ADSCredentialTFAHandler.clearPhaseKeys(
               tfaObject, tfaType.getParsedPhaseExpression().getJSONObject(ADSCredentialTFAConstants.ADSTFAPhase.TFA_REQUEST.getPhaseTypeName())
            );
            ADSCredentialTFAHandler.processServerResponse(response.getContentAsJSONObject(), phaseObject, tfaObject);
         } else {
            tfaObject.put("IS_SUCCESS", Boolean.FALSE);
         }

         return tfaObject;
      }
   }
}
