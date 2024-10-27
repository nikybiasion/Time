$(document).ready(function() {
    var currenttz="";

    $.get("/gettimezone", function(data){
        //$("#tzselect").val(data.toString()).change();
        currenttz=data.toString();
    });
    $.get("/wifiMode", function(data){
        $("input[name=wifiMode][value='"+data.toString()+"']").prop("checked",true);
    });
    $.get("/wifiSSID", function(data){
        $("#wifiSSID").val(data.toString());
    });
    $.get("/wifiPASS", function(data){
        $("#wifiPASS").val(data.toString());
    });

    $.getJSON('tz.json', function(data) {
        var output = '';
        $.each(data, function(k, obj) {
            output += '<option value="' + k + '">'+k+'</option>';
        });
        $('#tzselect').html(output);
        $('#tzselect option[value="'+currenttz+'"]').attr('selected','selected');
    });

    $('#tzsearch').keyup(function() {
        var searchField = $('#tzsearch').val();
        $.getJSON('tz.json', function(data) {
            var output = '<option value="' + currenttz + '" selected>'+currenttz+'</option>';
            $.each(data, function(k, obj) {
                    if(k.match(new RegExp(searchField, "i")) && k != currenttz) {
                    output += '<option value="' + k + '" tzcode="' + obj+'">'+k+'</option>';
                }
            });
            $('#tzselect').html(output);
        });
    });
});