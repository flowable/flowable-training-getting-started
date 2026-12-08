/*
 * Flowable Work customizations. Loaded by Work's frontend from ext/custom.js; no build step needed.
 *
 * FlowMail: a "Mail" page in Work's menu that shows the mailboxes of Work's dummy mail server
 * (com.flowable.gsd.work.mail): every mail the processes and cases send, and the mail you write
 * here, e.g. to trigger a trainingmail:// Email Inbound Channel.
 *
 * Shown to users whose user definition allows the feature "flowmail" (see user-definitions.user.json).
 */
(function () {
    var React = window.flowable.React;
    var h = React.createElement;
    var useState = React.useState;
    var useEffect = React.useEffect;
    var useCallback = React.useCallback;

    // Work's root URL, taken from this script's own address (.../ext/custom.js), so the API is found
    // whatever page of Work is open.
    var script = document.currentScript;
    var root = script && script.src ? script.src.replace(/ext\/custom\.js.*$/, '') : '/';
    var api = root + 'flowmail-api';

    function xsrfToken() {
        var match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
        return match ? decodeURIComponent(match[1]) : null;
    }

    function call(method, path, body) {
        var headers = {Accept: 'application/json'};
        if (body !== undefined) {
            headers['Content-Type'] = 'application/json';
        }
        var token = xsrfToken();
        if (token) {
            headers['X-XSRF-TOKEN'] = token;
        }
        return fetch(api + path, {
            method: method,
            credentials: 'same-origin',
            headers: headers,
            body: body === undefined ? undefined : JSON.stringify(body)
        }).then(function (response) {
            if (response.status === 204) {
                return null;
            }
            return response.json().catch(function () {
                return {};
            }).then(function (json) {
                if (!response.ok) {
                    throw new Error(json.error || json.message || ('HTTP ' + response.status));
                }
                return json;
            });
        });
    }

    function formatDate(iso) {
        return iso ? new Date(iso).toLocaleString() : '';
    }

    function MailboxList(props) {
        var mailboxes = props.mailboxes;
        var [custom, setCustom] = useState('');

        function item(box) {
            return h('li', {
                    key: box.address,
                    className: 'flowmail-mailbox' + (box.address === props.selected ? ' flowmail-selected' : ''),
                    onClick: function () {
                        props.onSelect(box.address);
                    },
                    title: box.address
                },
                h('span', {className: 'flowmail-mailbox-name'}, box.name || box.address),
                box.name ? h('span', {className: 'flowmail-mailbox-address'}, box.address) : null,
                box.unread > 0 ? h('span', {className: 'flowmail-badge'}, box.unread) : null);
        }

        return h('div', {className: 'flowmail-column flowmail-mailboxes'},
            h('button', {className: 'flowmail-button flowmail-primary flowmail-new', onClick: props.onNew}, '＋ New mail'),
            h('h3', null, 'Users'),
            h('ul', null, mailboxes.users.map(item)),
            mailboxes.others.length ? h('h3', null, 'Other addresses') : null,
            h('ul', null, mailboxes.others.map(item)),
            h('form', {
                    className: 'flowmail-open',
                    onSubmit: function (event) {
                        event.preventDefault();
                        if (custom.trim()) {
                            props.onSelect(custom.trim().toLowerCase());
                            setCustom('');
                        }
                    }
                },
                h('input', {
                    placeholder: 'Open any address…', value: custom, onChange: function (event) {
                        setCustom(event.target.value);
                    }
                })));
    }

    function MailList(props) {
        return h('div', {className: 'flowmail-column flowmail-list'},
            h('div', {className: 'flowmail-tabs'},
                ['inbox', 'sent'].map(function (folder) {
                    return h('button', {
                        key: folder,
                        className: folder === props.folder ? 'flowmail-tab flowmail-tab-active' : 'flowmail-tab',
                        onClick: function () {
                            props.onFolder(folder);
                        }
                    }, folder === 'inbox' ? 'Inbox' : 'Sent');
                })),
            props.mails.length === 0 ? h('p', {className: 'flowmail-empty'}, 'No mail yet') : null,
            h('ul', null, props.mails.map(function (mail) {
                return h('li', {
                        key: mail.id,
                        className: 'flowmail-summary' + (mail.read ? '' : ' flowmail-unread')
                            + (mail.id === props.selected ? ' flowmail-selected' : ''),
                        onClick: function () {
                            props.onOpen(mail.id);
                        }
                    },
                    h('div', {className: 'flowmail-summary-top'},
                        h('span', null, props.folder === 'sent' ? 'To: ' + mail.to : mail.from),
                        h('span', {className: 'flowmail-date'}, formatDate(mail.sentAt))),
                    h('div', {className: 'flowmail-subject'},
                        (mail.subject || '(no subject)') + (mail.attachments ? ' 📎' : '')));
            })));
    }

    function MailDetail(props) {
        var mail = props.mail;
        if (!mail) {
            return h('div', {className: 'flowmail-column flowmail-detail flowmail-empty'}, 'Select a mail');
        }
        function line(label, value) {
            return value ? h('div', {className: 'flowmail-header-line'}, h('b', null, label + ': '), value) : null;
        }
        return h('div', {className: 'flowmail-column flowmail-detail'},
            h('div', {className: 'flowmail-detail-actions'},
                h('button', {className: 'flowmail-button', onClick: props.onReply}, 'Reply'),
                h('button', {className: 'flowmail-button flowmail-danger', onClick: props.onDelete}, 'Delete')),
            h('h2', null, mail.subject || '(no subject)'),
            line('From', mail.from), line('To', mail.to), line('Cc', mail.cc), line('Bcc', mail.bcc),
            line('Date', formatDate(mail.sentAt)),
            mail.attachments.length ? h('div', {className: 'flowmail-attachments'}, mail.attachments.map(function (a) {
                return h('a', {
                    key: a.id, href: api + '/entries/' + mail.id + '/attachments/' + a.id, target: '_blank', rel: 'noopener'
                }, '📎 ' + a.filename);
            })) : null,
            mail.html
                ? h('iframe', {className: 'flowmail-html', sandbox: '', src: api + '/entries/' + mail.id + '/html', title: 'Mail'})
                : h('pre', {className: 'flowmail-text'}, mail.text || ''));
    }

    function Compose(props) {
        var [draft, setDraft] = useState(props.draft);
        var [error, setError] = useState(null);
        var [sending, setSending] = useState(false);

        function field(name, label, multiline) {
            return h('label', {className: 'flowmail-field'}, h('span', null, label),
                h(multiline ? 'textarea' : 'input', {
                    value: draft[name] || '', rows: multiline ? 10 : undefined,
                    onChange: function (event) {
                        var next = Object.assign({}, draft);
                        next[name] = event.target.value;
                        setDraft(next);
                    }
                }));
        }

        return h('div', {className: 'flowmail-overlay'},
            h('form', {
                    className: 'flowmail-compose',
                    onSubmit: function (event) {
                        event.preventDefault();
                        setSending(true);
                        call('POST', '/messages', draft).then(function () {
                            props.onSent(draft.from);
                        }, function (e) {
                            setError(e.message);
                            setSending(false);
                        });
                    }
                },
                h('h2', null, 'New mail'),
                field('from', 'From'), field('to', 'To'), field('cc', 'Cc'), field('subject', 'Subject'),
                field('text', 'Text', true),
                error ? h('p', {className: 'flowmail-error'}, error) : null,
                h('div', {className: 'flowmail-detail-actions'},
                    h('button', {type: 'button', className: 'flowmail-button', onClick: props.onCancel}, 'Cancel'),
                    h('button', {type: 'submit', className: 'flowmail-button flowmail-primary', disabled: sending}, 'Send'))));
    }

    function FlowMailApp() {
        var [me, setMe] = useState(null);
        var [mailboxes, setMailboxes] = useState({users: [], others: []});
        var [address, setAddress] = useState(null);
        var [folder, setFolder] = useState('inbox');
        var [mails, setMails] = useState([]);
        var [openId, setOpenId] = useState(null);
        var [mail, setMail] = useState(null);
        var [draft, setDraft] = useState(null);
        var [error, setError] = useState(null);

        var refresh = useCallback(function () {
            call('GET', '/mailboxes').then(setMailboxes, function (e) {
                setError(e.message);
            });
            if (address) {
                call('GET', '/mailboxes/' + encodeURIComponent(address) + '/' + folder).then(setMails, function (e) {
                    setError(e.message);
                });
            }
        }, [address, folder]);

        useEffect(function () {
            call('GET', '/me').then(function (who) {
                setMe(who);
                setAddress(function (current) {
                    return current || who.address;
                });
            }, function (e) {
                setError(e.message);
            });
        }, []);

        useEffect(function () {
            refresh();
            var timer = setInterval(refresh, 5000);
            return function () {
                clearInterval(timer);
            };
        }, [refresh]);

        useEffect(function () {
            if (!openId) {
                setMail(null);
                return;
            }
            call('GET', '/entries/' + openId).then(setMail, function (e) {
                setError(e.message);
            });
        }, [openId]);

        function select(newAddress) {
            setAddress(newAddress);
            setOpenId(null);
        }

        return h('div', {className: 'flowmail'},
            h('div', {className: 'flowmail-toolbar'},
                h('h1', null, 'Mail'),
                h('span', {className: 'flowmail-current'}, address || ''),
                h('button', {className: 'flowmail-icon-button', onClick: refresh, title: 'Refresh'}, '⟳')),
            error ? h('p', {
                className: 'flowmail-error', onClick: function () {
                    setError(null);
                }
            }, error) : null,
            h('div', {className: 'flowmail-body'},
                h(MailboxList, {
                    mailboxes: mailboxes, selected: address, onSelect: select,
                    onNew: function () {
                        setDraft({from: address || (me && me.address) || '', to: '', cc: '', subject: '', text: ''});
                    }
                }),
                h(MailList, {
                    mails: mails, folder: folder, selected: openId,
                    onFolder: function (f) {
                        setFolder(f);
                        setOpenId(null);
                    },
                    onOpen: function (id) {
                        setOpenId(id);
                        setTimeout(refresh, 300);
                    }
                }),
                h(MailDetail, {
                    mail: mail,
                    onDelete: function () {
                        call('DELETE', '/entries/' + mail.id).then(function () {
                            setOpenId(null);
                            refresh();
                        }, function (e) {
                            setError(e.message);
                        });
                    },
                    onReply: function () {
                        var quoted = (mail.text || '').split('\n').map(function (l) {
                            return '> ' + l;
                        }).join('\n');
                        setDraft({
                            from: address, to: folder === 'sent' ? mail.to : mail.from, cc: '',
                            subject: /^re:/i.test(mail.subject || '') ? mail.subject : 'Re: ' + (mail.subject || ''),
                            text: '\n\n' + quoted
                        });
                    }
                })),
            draft ? h(Compose, {
                draft: draft,
                onCancel: function () {
                    setDraft(null);
                },
                onSent: function (from) {
                    setDraft(null);
                    if (from && from.toLowerCase() === address) {
                        setFolder('sent');
                    }
                    refresh();
                }
            }) : null);
    }

    window.flowable.externals = {
        applications: [
            {
                applicationId: 'flowmail',
                label: 'Mail',
                icon: 'envelope',
                component: function (props) {
                    return h(FlowMailApp, props);
                }
            }
        ],
        applicationSorting: {flowmail: 90}
    };
})();
