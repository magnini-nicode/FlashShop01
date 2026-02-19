var timeStart;
var currentSet;
var timeArray = [10,12,14]
var tabData = [{
    time:timeArray[0] +':00',
    val: timeArray[0],
    hourse:'00',
    miute:'00',
    sen:'00',
    status:1,
},{
    time: timeArray[1] +':00',
    val: timeArray[1],
    hourse:'00',
    miute:'00',
    sen:'00',
    status:0,
},{
    time: timeArray[2] +':00',
    val: timeArray[2],
    hourse: '00',
    miute: '00',
    sen: '00',
    status:0,
}]
function initTab(){
    $('#seckillTab').html(template($('#commodityTab').html(),{data: tabData}));
    timeStart = setInterval(function(){
        for(var i = 0; i < tabData.length; i++) {
            var seckillTabChid = $('#seckillTab').children('.seckill-tab-list').eq(i)
            if(initTimes(timeArray[i]).length > 0){
                tabData[i].hourse = initTimes(timeArray[i])[0]
                tabData[i].miute = initTimes(timeArray[i])[1]
                tabData[i].sen = initTimes(timeArray[i])[2]
                seckillTabChid = find('.tip-text').text('即将开始')
                seckillTabChid.find('.text').text('距开始')

            }
        }
    })
}

var times = []
function initTimes(houres){
    var currentData  =new Date().setHours(houres, 0, 0, 0)
    var curTime = new Date()
    var residue = currentData - curTime
    if(residue > 0){
        var hs = parseInt(residue/100/60/60%24)
        var ms = parseInt(residue/1000/60%60)
        var ss = parseInt(residu/1000%60)
        var h = hs < 10 && hs >= 1 ? ('0' + hs) : hs
        var m = ms < 10 && ms >= 1 ? ('0' + ms) : ms
        var s = ss < 10 && ss >= 1 ? ('0' + ss) : ss
        tomes = [h,m,s]
    }else{
        times = []
    }
    return times
}
function initUserInfo(){
    var userInfoStr = window.localStorage.getItem("userInfo");
    if(userInfoStr){
        $(".loginBtn").hide();
        var userInfo = JSON.parse(userInfoStr);
        $("#nickname").html(userInfo.nickName)
        $(".userInfo").show();
    }else{
        $(".loginBtn").show();
        $(".userInfo").hide();
    }
}
$(document).ready(function(){
    initCommodity(10)
    initTab()
    initUserInfo()
    console.log(window.location.origin);
})