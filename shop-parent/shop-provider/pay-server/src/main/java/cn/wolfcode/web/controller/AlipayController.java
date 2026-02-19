package cn.wolfcode.web.controller;

import cn.wolfcode.common.exception.BusinessException;
import cn.wolfcode.common.web.CodeMsg;
import cn.wolfcode.common.web.Result;
import cn.wolfcode.config.AlipayProperties;
import cn.wolfcode.domain.PayVo;
import cn.wolfcode.domain.RefundVo;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradeFastpayRefundQueryRequest;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeRefundRequest;
import com.alipay.api.response.AlipayTradeFastpayRefundQueryResponse;
import com.alipay.api.response.AlipayTradeRefundResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/alipay")
public class AlipayController {
    @Autowired
    private AlipayClient alipayClient;
    @Autowired
    private AlipayProperties alipayProperties;

    @PostMapping("/refund")
    public Result<Boolean> refund(@RequestBody RefundVo vo){
        AlipayTradeRefundRequest request = new AlipayTradeRefundRequest();

        JSONObject bizContent = new JSONObject();
        bizContent.put("out_trade_no", vo.getOutTradeNo());
        bizContent.put("refund_amount", vo.getRefundAmount());
        bizContent.put("refund_reason", vo.getRefundReason());
        request.setBizContent(bizContent.toJSONString());

        try{
            AlipayTradeRefundResponse response = alipayClient.execute(request);
            log.info("[支付宝接口] 获取退款响应结果：{}", JSON.toJSONString(response));

            if(!"10000".equals(response.getCode())){
                throw new BusinessException(new CodeMsg(500500, response.getMsg()));
            }

            if(!"Y".equals(response.getFundChange())){
                AlipayTradeFastpayRefundQueryRequest refundQueryRequest = new AlipayTradeFastpayRefundQueryRequest();

                bizContent =  new JSONObject();
                bizContent.put("out_trade_no", response.getOutTradeNo());
                bizContent.put("out_request_no", vo.getOutTradeNo());

                refundQueryRequest.setBizContent(bizContent.toString());
                AlipayTradeFastpayRefundQueryResponse refundQueryResponse = alipayClient.execute(refundQueryRequest);
                log.info("[支付宝接口] 查询退款结果：{}", JSON.toJSONString(refundQueryResponse));

                if(!"REFUND_SUCCESS".equals(refundQueryResponse.getRefundStatus())){
                    return Result.success(false);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return Result.success(true);

    }

    @PostMapping("/doPay")
    public Result<String> doPay(@RequestBody PayVo vo){
        try{
            AlipayTradePagePayRequest request = this.buildRequest(vo);
            String body = alipayClient.pageExecute(request).getBody();
            System.out.println(body);
            return Result.success(body);
        }catch (Exception e){
            e.printStackTrace();
            return Result.error(new CodeMsg(500401, e.getMessage()));
        }

    }

    @PostMapping("/checkRSASignature")
    public Result<Boolean> checkRSASignature(@RequestBody Map<String,String> params)throws AlipayApiException {
        boolean signVerified = AlipaySignature.rsaCheckV1(params, alipayProperties.getAlipayPublicKey(), alipayProperties.getCharset(), alipayProperties.getSignType());
        return Result.success(signVerified);
    }

    private AlipayTradePagePayRequest buildRequest(PayVo vo){
        AlipayTradePagePayRequest alipayRequest = new AlipayTradePagePayRequest();

        alipayRequest.setReturnUrl(vo.getReturnUrl());
        alipayRequest.setNotifyUrl(vo.getNotifyUrl());

        JSONObject json = new JSONObject();
        json.put("out_trade_no", vo.getOutTradeNo());
        json.put("total_amount", vo.getTotalAmount());
        json.put("subject", vo.getSubject());
        json.put("body", vo.getBody());
        json.put("product_code", "FAST_INSTANT_TRADE_PAY");

        alipayRequest.setBizContent(json.toJSONString());
        return alipayRequest;
    }

}
