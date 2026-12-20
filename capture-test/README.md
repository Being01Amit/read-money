# Capture Test

A throwaway app that records which payment alerts your phone really shows. It has no internet permission and is left out of phone backups.

## Install on the Galaxy S24+

1. On the phone, open **Settings > About phone > Software information** and tap **Build number** seven times.
2. Open **Settings > Developer options** and turn on **USB debugging**. If it is blocked, Samsung's Auto Blocker may be on, under **Settings > Security and privacy**. Turn it off for the install, then turn it back on.
3. Connect the phone by USB and accept the prompt.
4. In Android Studio, sync the project. Choose **capture-test** in the run list and the S24+ as the device, then press Run.

## Set up

1. On the **Setup** tab, turn on notification access.
2. Open the battery setting and add Capture Test to **Never sleeping apps**.
3. Turn on your messaging app, Gmail and your UPI apps.
4. Allow each bank sender. Type the name in, or wait for it to appear under "Waiting for you". Once a sender is allowed, alerts still on screen are picked up.

### Your banks and apps

Turn on **Google Pay**, **Paytm** and **Samsung Wallet** (it contains Samsung Pay), along with **Messages, by Samsung** and Gmail. Turn on the **Kotak**, **HDFC** and **IOB Connect** apps too. They may alert you about small payments that get no SMS.

| Bank | Sender names to type in |
|---|---|
| Kotak | `VM-KOTAKB-S`, `VM-KOTAKD-S` and `Kotak Mahindra Bank` |
| HDFC | `VM-HDFCBK-S` |
| Indian Overseas Bank | `VM-IOBCHN-S` |

The first two letters and the last one do not matter. These names come from public samples, so also check "Waiting for you" for others, including the banks' email names.

Samsung menu names can differ slightly between versions.

## Run the test

- Start before 1 January 2027 and continue for at least two weeks after it.
- Use the phone as usual. After using a one-time code, clear its notification. While it stays on screen, Android may hide later payment alerts from the same bank.
- About once a week, copy your payments from the bank statement into the **Results** tab. Do not copy them from the Alerts tab, or missed payments will not show up.
- Open the **Setup** tab every few days, and after each app update. If it says "Not connected", tap **Reconnect**. Alerts still on screen are picked up, but cleared ones are lost.
- Keep the app until you have saved what you need. Uninstalling it deletes all its data.

## Read the result

| Result | Meaning |
|---|---|
| At least 90% above ₹500 and at least 70% at ₹500 or less | Build the app as planned |
| Small payments below 70% | Build it, but rely more on quick manual entry |
| Large payments below 90% | Find out why before building. Check "Hidden by Android" first |
