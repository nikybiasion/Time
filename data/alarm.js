const form = document.getElementById('alarmForm');
const errorMessage = document.getElementById('errorMessage');

form.addEventListener('submit', function (event) {
    event.preventDefault();

    errorMessage.style.display = 'none';

    const alarmTime = document.getElementById('alarmTime').value;
    const alarmDate = document.getElementById('alarmDate').value;
    const alarmLabel = document.getElementById('alarmLabel').value;
    const selectedDays = Array.from(document.querySelectorAll('input[name="daysOfWeek"]:checked'))
        .map(checkbox => parseInt(checkbox.value));

    if (!alarmTime) {
        errorMessage.textContent = 'Inserisci un orario per la sveglia.';
        errorMessage.style.display = 'block';
        return;
    }

    const formData = new FormData();
    formData.append("alarmTime", alarmTime);
    formData.append("alarmDate", alarmDate);
    formData.append("alarmLabel", alarmLabel);
    formData.append("selectedDays", JSON.stringify(selectedDays));

    fetch('http://coolclock.local/setalarm', {
        method: 'POST',
        body: formData
    })
        .then(response => response.json())
        .then(data => {
            if (data.success) {
                alert("Sveglia impostata correttamente!");
                form.reset();
            } else {
                errorMessage.textContent = data.message || "Errore nell'impostazione della sveglia.";
                errorMessage.style.display = 'block';
            }
        })
        .catch(error => {
            errorMessage.textContent = "Errore di comunicazione con il server.";
            errorMessage.style.display = 'block';
            console.error('Error:', error);
        });
});