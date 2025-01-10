$(document).ready(function() {
    var currenttz="";

    $.get("/gettimezone", function(data){
        //currenttz=data.toString();
        $("#tzinput").val(data.toString());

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




    const input = document.getElementById("tzinput");
    const resultsBox = document.getElementById("timezone-results");
    let timezonesArray = []; // Definisci timezonesArray qui
    let initialValue = input.value; //$('#tzinput').val();

    $.getJSON("tz.json", function(json) {
        const timezones = json;
        timezonesArray = Object.keys(timezones);
        initialValue = input.value;//timezonesArray[0];
        //input.value = initialValue; // Inizializza l'input con la prima timezone

        input.addEventListener("input", function() {
            const searchTerm = input.value.toLowerCase();
            resultsBox.innerHTML = "";

            if (searchTerm.length < 2) {
                return;
            }

            let resultsCount = 0;
            for (const timezone of timezonesArray) {
                if (timezone.toLowerCase().startsWith(searchTerm)) {
                    const resultElement = document.createElement("div");
                    resultElement.classList.add("result");
                    resultElement.textContent = timezone;
                    resultElement.addEventListener("click", function() {
                        input.value = timezone;
                        resultsBox.innerHTML = "";
                        initialValue = timezone;
                    });
                    resultsBox.appendChild(resultElement);
                    resultsCount++;
                }
                if (resultsCount >= 5) break;
            }
        });

        input.addEventListener("blur", function() {
            const inputValue = input.value;
            if (!timezonesArray.includes(inputValue)) {
                input.value = initialValue;
            }
        });

        // Gestione del click fuori dal box risultati
        document.addEventListener('click', function(event) {
            if (!event.target.closest('.timezone-search')) {
                resultsBox.innerHTML = '';
            }
        });
    });


});