# Changelog

All notable changes to Task Calendar are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed

- Two versions of the app: one without server support and without permission to use the network, and one that syncs with a server
- Background sync only while signed in to a server
- Text on the permissions page
- Android 17 targeted: the sync version asks for access to the local network
- Plain HTTP only for servers on the local network or a private VPN, in the app and the server

## [0.4.0] - 2026-12-16

### Changed

- Colours, type and shapes follow Material 3 in the app and on the web page, with the system font in place of Figtree
- Today marked in the primary colour
- Add as a floating button on Calendar and Schedule
- Top app bars on Schedule and Settings, default menus and an outlined Skip button
- Schedule rows with only an overdue date in red, and no date under Today
- "Notification" renamed to "Reminder"
- Text under Import in Settings

## [0.3.0] - 2026-12-08

### Added

- Week and Day views with an all-day strip, an hour axis, overlapping items side by side and a line for the current time. A tap on an empty place starts an item at that time
- A month and year picker that opens from the title of the calendar, with Go to date
- Today button that shows the day number and appears when the view is away from today
- Time format (system, 12-hour or 24-hour) and first day of the week, in Settings under Date and time
- Six colour themes and a pure black option, in Settings under Appearance
- Export and import of tasks, events and history as a file, in Settings under Data
- A page that asks for notifications and battery use at the first start, and the same under Permissions in Settings
- About page with links and licenses
- Settings opens pages for Appearance, Date and time, Permissions, Server, Data and About
- Web page: the same themes, views and wording, and settings for the theme, the time format and the first day of the week, kept in the browser

### Changed

- Dates and times follow the language of the phone or browser
- The server is connected in Settings under Server, and nothing else in the app mentions it before that
- Agenda is now Schedule
- "Does not repeat" is now "Never", and a task that does not repeat shows "Due" and no repeat line
- Empty screens have no Add button, the one in the top bar adds
- New app icon
- New typeface, shapes and menus
- Round button of a task fills and draws a tick when it is marked as done

## [0.2.0] - 2026-12-06

### Added

- Names of tasks and events in the days of the month view, with a count of the rest
- Day list that opens from a day, with a round button to mark a task as done
- Undo after marking a task as done or skipped
- Custom repeat intervals
- Question before a changed form is closed
- Month and day side by side on tablets and unfolded phones
- Agenda view, entry details and history on the web page

### Changed

- New design of the app, widget, notification and web page, in light and dark
- Reminder type renamed to Event
- Due tab renamed to Agenda
- Widget renamed to Upcoming
- "From completion date" renamed to "After completion"
- Message text of the sign-in and delete dialogs

### Fixed

- Month and scroll position lost after opening an entry and going back
- Calendar days cut off at large text sizes
- Dates and times cut off in the pickers on small screens
- Reminder not shown when a time zone change moved past its time
- Agenda position lost after rotating the screen
- Buttons of a dialog hidden behind the keyboard

## [0.1.0] - 2026-12-05

### Added

- First release
