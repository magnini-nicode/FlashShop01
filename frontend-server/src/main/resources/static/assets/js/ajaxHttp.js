function ajaxHttp(obj, callback, err){
   $.ajax(window.location.origin+":9000"+obj.url,{
      type: obj.type || 'GET',
      contentType: obj.contentType || 'application/json;charset=UTF-8',
      headers:{'token':localStorage.getItem('token')},
      data: obj.data || {},
      success: function(res){
         if(res.code == 200){
            callback(res);
         }else{
            if(res.code===-2||res.code===-3){
               localStorage.removeItem('token');
               $('.commodity-header').find('.seckill-shopping').css('display','block')
               setTimeout(function(){
                  layer.confirm('请先登录',{
                     btn:['马镫','取消']
                  },function(){
                     window.location.herf = '/login.html'
                  },function(index){
                     layer.close(index)
                  });
               },200)
            }else{
               layer.msg(res.msg)
            }
         }
      },
      error: err || defaultError
   })
}
function defaultError(){
   layer.msg('网络繁忙')
}

