package cn.wolfcode.web.controller;

import cn.wolfcode.common.web.Result;
import cn.wolfcode.common.web.anno.RequireLogin;
import cn.wolfcode.domain.OrderInfo;
import cn.wolfcode.feign.AlipayFeignApi;
import cn.wolfcode.service.IOrderInfoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

@RestController
@RequestMapping("/orderPay")
@RefreshScope
@Slf4j
public class OrderPayController {
    @Autowired
    private IOrderInfoService orderInfoService;
    @Autowired
    private AlipayFeignApi alipayFeignApi;
    @Value("${pay.frontEndPayUrl}")
    private String frontEndPayUrl;

    @GetMapping("/refund")
    public Result<String> refund(String orderNo, @RequestHeader("token") String token){
        orderInfoService.refund(orderNo,token);
        return Result.success("退款成功");
    }

    @RequireLogin
    @GetMapping("/pay")
    public Result<String> alipay(String orderNo,Integer type,@RequestHeader("token") String token){
        if(OrderInfo.PAY_TYPE_ONLINE == type){
            return Result.success(orderInfoService.alipay(orderNo,token));
        }

        orderInfoService.integralPay(orderNo,token);
        return Result.success("支付成功");
    }

    @GetMapping("/return_url")
    public void returnUrl(HttpServletRequest request, HttpServletResponse resp) throws Exception{
        Map<String, String> params = new HashMap<String, String>();
        Map<String, String[]> requestParams = request.getParameterMap();
        for(Iterator<String> iter = requestParams.keySet().iterator();iter.hasNext();){
           String name = (String)iter.next();
           String[] values = (String[]) requestParams.get(name);
           String valueStr = "";
           for(int i = 0; i < values.length; i++){
               valueStr = (i == values.length-1) ? valueStr + values[i] : valueStr + values[i] + ",";
           }

          // valueStr = new String(valueStr.getBytes("ISO-8859-1"),"UTF-8");
            params.put(name, valueStr);
        }

        log.info("[订单支付] 收到同步回调请求，请求参数：{}", params);

        Result<Boolean> result = alipayFeignApi.checkRSASignature(params);
        if(result == null || result.hasError() || !result.getData()){
            resp.getWriter().write("<h1>支付宝同步回调签名验证失败</h1>");
            return;
        }

        String orderNo = request.getParameter("order_trade_no");
        resp.sendRedirect(frontEndPayUrl + orderNo);
    }

    @PostMapping("/notify_url")
    public String notifyUrl(HttpServletRequest request, HttpServletResponse resp) throws Exception{
        Map<String,String> params = new HashMap<>();
        Map<String, String[]> requestParams = request.getParameterMap();
        for(Iterator<String> iter = requestParams.keySet().iterator();iter.hasNext();){
            String name = (String) iter.next();
            String[] values = (String[]) requestParams.get(name);
            String valueStr = "";
            for(int i = 0; i < values.length; i++){
                valueStr = (i == values.length - 1) ? valueStr + values[i]
                        : valueStr + values[i] + ",";
            }

            params.put(name, valueStr);
        }

        log.info("[订单支付] 收到异步回调请求，请求参数：{}", params);

        Result<Boolean> result = alipayFeignApi.checkRSASignature(params);
        if(result == null || result.hasError() || !result.getData()){
            return "error";
        }

        String orderNo = request.getParameter("order_trade_no");
        String tradeNo = request.getParameter("trade_no");
        String trade_status = request.getParameter("trade_status");
        String totalAmount = request.getParameter("total_amount");

        if("TRADE_FINISHED".equals(trade_status)){
            log.info("[订单支付] 订单已过退款时间，标记订单为完成状态，不可再退款");
        }else if("TRADE_SUCCESS".equals(trade_status)){
            orderInfoService.alipaySuccess(orderNo,tradeNo,totalAmount);
        }
        return "success";
    }


}
