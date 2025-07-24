$.fn.serializeObject = function()
{
    var o = {};
    var a = this.serializeArray();
    $.each(a, function() {
        if (o[this.name] !== undefined) {
            if (!o[this.name].push) {
                o[this.name] = [o[this.name]];
            }
            o[this.name].push(this.value || '');
        } else {
            o[this.name] = this.value || '';
        }
    });
    return o;
};

//main function to be called on submit
function processData(form) {
	var formData = $(form).serialize();

	console.log('formData=' + formData);
	if (navigator.onLine) {
		sendDataToServer(formData, $(form).attr('action'));
	} else {
		saveDataLocally(formData, $(form).attr('action'));
	}
}

// called on submit if device is online from processData()
function sendDataToServer(dataString, formAction) {
	$.mobile.showPageLoadingMsg();
	
	$.ajax({
		type: "POST",
		url: formAction,
		crossDomain: false,		
		data: dataString
	})
	.done( function( data, textStatus, jqXHR ) {
//		console.log(textStatus);
	})
	.fail( function (  jqXHR, textStatus, errorThrown ) {
		console.log(errorThrown);
	});
	
	$.mobile.hidePageLoadingMsg();
}

// called on submit if device is offline from processData()
function saveDataLocally(dataString, formAction) {

	var timeStamp = new Date();
	timeStamp.getTime();

	try {
		localStorage.setItem(timeStamp, dataString);
		localStorage.setItem(timeStamp + "_action", formAction);
		console.log('Saved locally: ' + dataString + ' ' + formAction);
	} catch (e) {

		if (e == QUOTA_EXCEEDED_ERR) {
			console.log('Quota exceeded!');
		}
	}

	$('#local-count').text(window.localStorage.length / 2);
}

// called if device goes online or when app is first loaded and device is online
// only sends data to server if locally stored data exists
function sendLocalDataToServer() {

	$('#connStatus').text('Online');

	var i = 0, dataStringKey = '', formActionKey = '';

	while (i <= window.localStorage.length - 2) {

		dataStringKey = localStorage.key(i);
		formActionKey = localStorage.key(i + 1);

		if (dataStringKey && formActionKey) {
			setTimeout(function() { sendDataToServer(localStorage.getItem(dataStringKey), localStorage.getItem(formActionKey)); }, 1000);
			window.localStorage.removeItem(dataStringKey);
			window.localStorage.removeItem(formActionKey);
		} else {
			i++;
		}
	}

	$('#local-count').text(window.localStorage.length / 2);
}

// called when device goes offline
function notifyUserIsOffline() {
	$('#connStatus').text('Offline');
}

// called when DOM has fully loaded
function loaded() {
	console.log('Loaded!');
	console.log('Online: ' + navigator.onLine);
	// update local storage count
	var length = window.localStorage.length;
	$('#local-count').text(length);

	// if online
	if (navigator.onLine) {
		console.log('ConnStatus: ' + $('#connStatus'));
		// update connection connStatus
		$('#connStatus').text('Online');
		console.log('ConnStatus: ' + $('#connStatus'));

		// if local data exists, send try post to server
		if (length !== 0) {
			sendLocalDataToServer();
		}
	}

	// listen for connection changes
	window.addEventListener('online', sendLocalDataToServer, false);
	window.addEventListener('offline', notifyUserIsOffline, false);
	
	$("#measurementRecordForm").submit(function( event ) {
		event.preventDefault();
		processData(this);
	});
}

$(document).on('pagecreate', function(){
	loaded();
});
