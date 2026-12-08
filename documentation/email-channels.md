# Email in Flowable Work (FlowMail)

Work has a built-in dummy mail server. You read and write its mails on the **Mail** page in Work's menu.

**Sending:** a normal Mail task needs no configuration. The mail lands in the recipient's inbox on the Mail page.

**Receiving:** create an *Inbound* channel of type *Email* with a URL like `trainingmail://intake@flyable.com`.
Create an event with the fields `from`, `subject` and `content`, and set the channel's event key detection to a
*fixed value* with that event's key. Start your process or case with that event, and publish all of them in one app.
To test it, use **New mail** on the Mail page and write to that address from any sender.

Good to know:
- Mail is kept in memory only, so restarting Work empties all mailboxes.
- A channel only picks up unread mail. If you open a mail before the channel has picked it up, send it again.
- Set `flowmail.enabled=false` to use a real SMTP server instead.
