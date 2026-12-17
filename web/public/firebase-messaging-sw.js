/* ASTRA Firebase Cloud Messaging Service Worker */
self.addEventListener('push', function (event) {
  let payload = { title: 'ASTRA Emergency Alert', body: 'Open ASTRA for details.' };
  try {
    if (event.data) {
      const json = event.data.json();
      payload.title = json.notification?.title || json.data?.title || payload.title;
      payload.body = json.notification?.body || json.data?.body || payload.body;
    }
  } catch {
    // Fallback to default payload
  }

  event.waitUntil(
    self.registration.showNotification(payload.title, {
      body: payload.body,
      icon: '/astra-icon.svg',
      badge: '/astra-icon.svg',
      vibrate: [300, 150, 300],
      requireInteraction: true,
    })
  );
});

self.addEventListener('notificationclick', function (event) {
  event.notification.close();
  event.waitUntil(clients.openWindow('/'));
});
